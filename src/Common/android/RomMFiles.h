#pragma once

#include <cstddef>
#include <cstdint>
#include <functional>
#include <istream>
#include <memory>
#include <string>
#include <string_view>

// Games in RomM have paths of the form romm://<file id>/<file name>. The app's library says how they are read.
namespace RomMFiles
{
	class File
	{
	  public:
		virtual ~File() = default;
		virtual uint64_t GetSize() const = 0;
		// reads up to length bytes, fewer at the end of the file or after an error
		virtual size_t ReadAt(uint64_t offset, void* data, size_t length) = 0;
	};

	using Opener = std::function<std::unique_ptr<File>(const std::string& path)>;

	bool IsStreamed(std::string_view path);

	void SetOpener(Opener opener);

	// null if the file can't be opened
	std::unique_ptr<std::istream> Open(const std::string& path);

	using FrameListener = void (*)();
	void SetFrameListener(FrameListener listener);
	void FrameShown();
} // namespace RomMFiles
