#include "RomMFiles.h"

#include <algorithm>
#include <atomic>
#include <cstring>
#include <mutex>
#include <streambuf>
#include <vector>

namespace RomMFiles
{
	namespace
	{
		constexpr std::string_view PREFIX = "romm://";
		constexpr size_t BUFFER_SIZE = 4096;

		struct Hooks
		{
			std::mutex mutex;
			Opener opener;
		};

		// These are set while the library loads, maybe before the static objects of this file exist.
		Hooks& GetHooks()
		{
			static Hooks hooks;
			return hooks;
		}

		constinit std::atomic<FrameListener> s_frameListener{nullptr};

		// Small reads go through a buffer, larger ones straight to the file.
		class Buffer : public std::streambuf
		{
		  public:
			explicit Buffer(std::unique_ptr<File> file) : m_file(std::move(file)), m_buffer(BUFFER_SIZE) {}

		  protected:
			std::streamsize xsgetn(char* data, std::streamsize length) override
			{
				const std::streamsize buffered = std::min<std::streamsize>(length, egptr() - gptr());
				if (buffered > 0)
				{
					std::memcpy(data, gptr(), buffered);
					gbump(static_cast<int>(buffered));
				}
				const std::streamsize missing = length - buffered;
				if (missing == 0)
					return length;
				if (missing < static_cast<std::streamsize>(BUFFER_SIZE))
					return buffered + std::streambuf::xsgetn(data + buffered, missing);
				const size_t read = m_file->ReadAt(m_next, data + buffered, missing);
				MoveTo(m_next + read);
				return buffered + static_cast<std::streamsize>(read);
			}

			int_type underflow() override
			{
				if (gptr() < egptr())
					return traits_type::to_int_type(*gptr());
				const size_t read = m_file->ReadAt(m_next, m_buffer.data(), m_buffer.size());
				if (read == 0)
					return traits_type::eof();
				m_next += read;
				setg(m_buffer.data(), m_buffer.data(), m_buffer.data() + read);
				return traits_type::to_int_type(*gptr());
			}

			pos_type seekoff(off_type offset, std::ios_base::seekdir from, std::ios_base::openmode) override
			{
				const auto position = static_cast<off_type>(m_next) - (egptr() - gptr());
				if (from == std::ios_base::cur && offset == 0)
					return position;
				const off_type base = from == std::ios_base::beg ? 0 : from == std::ios_base::cur ? position : static_cast<off_type>(m_file->GetSize());
				if (base + offset < 0)
					return pos_type(off_type(-1));
				MoveTo(base + offset);
				return base + offset;
			}

			pos_type seekpos(pos_type position, std::ios_base::openmode mode) override
			{
				return seekoff(off_type(position), std::ios_base::beg, mode);
			}

		  private:
			void MoveTo(uint64_t position)
			{
				m_next = position;
				setg(nullptr, nullptr, nullptr);
			}

			std::unique_ptr<File> m_file;
			std::vector<char> m_buffer;
			uint64_t m_next = 0; // where the file is read next, after what is in the buffer
		};

		class Stream : public std::istream
		{
		  public:
			explicit Stream(std::unique_ptr<File> file) : std::istream(nullptr), m_buffer(std::move(file))
			{
				rdbuf(&m_buffer);
			}

		  private:
			Buffer m_buffer;
		};
	} // namespace

	bool IsStreamed(std::string_view path)
	{
		return path.starts_with(PREFIX);
	}

	void SetOpener(Opener opener)
	{
		Hooks& hooks = GetHooks();
		std::lock_guard lock(hooks.mutex);
		hooks.opener = std::move(opener);
	}

	std::unique_ptr<std::istream> Open(const std::string& path)
	{
		Opener opener;
		{
			Hooks& hooks = GetHooks();
			std::lock_guard lock(hooks.mutex);
			opener = hooks.opener;
		}
		// this can wait for the network, so it runs without the lock
		auto file = opener ? opener(path) : nullptr;
		return file ? std::make_unique<Stream>(std::move(file)) : nullptr;
	}

	void SetFrameListener(FrameListener listener)
	{
		s_frameListener = listener;
	}

	void FrameShown()
	{
		if (const auto listener = s_frameListener.load(std::memory_order_relaxed))
			listener();
	}
} // namespace RomMFiles
