// Runs on the build machine:
//   c++ -std=c++20 -I src src/android/tests/RomMFilesTest.cpp src/Common/android/RomMFiles.cpp -o romm-files-test && ./romm-files-test

#include "Common/android/RomMFiles.h"

#include <algorithm>
#include <cstdio>
#include <cstring>
#include <vector>

namespace
{
	int s_failures = 0;

#define CHECK(condition)                                                \
	if (!(condition))                                                   \
	{                                                                   \
		std::printf("%s:%d: %s is false\n", __func__, __LINE__, #condition); \
		s_failures++;                                                   \
	}

	struct Reads
	{
		std::vector<std::pair<uint64_t, size_t>> all;
		uint64_t failFrom = UINT64_MAX;
	};

	uint8_t ByteAt(uint64_t offset)
	{
		return static_cast<uint8_t>(offset * 31 + (offset >> 8));
	}

	class FakeFile : public RomMFiles::File
	{
	  public:
		FakeFile(uint64_t size, Reads& reads) : m_size(size), m_reads(reads) {}

		uint64_t GetSize() const override
		{
			return m_size;
		}

		size_t ReadAt(uint64_t offset, void* data, size_t length) override
		{
			m_reads.all.emplace_back(offset, length);
			if (offset >= m_size || offset >= m_reads.failFrom)
				return 0;
			length = std::min<uint64_t>(length, m_size - offset);
			for (size_t i = 0; i < length; i++)
				static_cast<uint8_t*>(data)[i] = ByteAt(offset + i);
			return length;
		}

	  private:
		uint64_t m_size;
		Reads& m_reads;
	};

	constexpr uint64_t SIZE = 6ull * 1024 * 1024 * 1024 + 5;

	std::unique_ptr<std::istream> OpenFake(Reads& reads)
	{
		RomMFiles::SetOpener([&reads](const std::string& path) -> std::unique_ptr<RomMFiles::File> {
			return path == "romm://7/Game.wua" ? std::make_unique<FakeFile>(SIZE, reads) : nullptr;
		});
		return RomMFiles::Open("romm://7/Game.wua");
	}

	bool IsContent(const std::vector<char>& data, uint64_t offset)
	{
		for (size_t i = 0; i < data.size(); i++)
			if (static_cast<uint8_t>(data[i]) != ByteAt(offset + i))
				return false;
		return true;
	}

	// The app sets its opener while its library loads, maybe before the static objects of RomMFiles.cpp.
	struct OpenerOnLoad
	{
		OpenerOnLoad()
		{
			RomMFiles::SetOpener([](const std::string&) { return std::make_unique<FakeFile>(1, m_reads); });
		}
		static inline Reads m_reads;
	} s_openerOnLoad;

	void KeepsAnOpenerSetOnLoad()
	{
		CHECK(RomMFiles::Open("romm://1/Any.wua"));
	}

	void KnowsItsPaths()
	{
		CHECK(RomMFiles::IsStreamed("romm://7/Game.wua"));
		CHECK(!RomMFiles::IsStreamed("content://romm/7"));
		CHECK(!RomMFiles::IsStreamed("/sdcard/romm://7"));
	}

	void ReadsWhereItIsToldTo()
	{
		Reads reads;
		auto stream = OpenFake(reads);
		CHECK(stream);
		if (!stream)
			return;
		const uint64_t offset = 5ull * 1024 * 1024 * 1024 + 123;
		std::vector<char> data(64 * 1024);
		stream->seekg(offset);
		stream->read(data.data(), data.size());
		CHECK(stream->gcount() == static_cast<std::streamsize>(data.size()));
		CHECK(IsContent(data, offset));
		// large reads go to the engine as they are, as it plans ahead by them
		CHECK(reads.all.size() == 1 && reads.all[0] == std::make_pair(offset, data.size()));
		CHECK(stream->tellg() == static_cast<std::streampos>(offset + data.size()));
	}

	void ReadsOnInSmallSteps()
	{
		Reads reads;
		auto stream = OpenFake(reads);
		if (!stream)
			return;
		std::vector<char> data(3000);
		stream->seekg(100);
		for (size_t i = 0; i < data.size(); i += 3)
			stream->read(data.data() + i, 3);
		CHECK(stream->good());
		CHECK(IsContent(data, 100));
		CHECK(reads.all.size() < 10);
		CHECK(stream->tellg() == std::streampos(3100));
	}

	void KnowsItsSize()
	{
		Reads reads;
		auto stream = OpenFake(reads);
		if (!stream)
			return;
		stream->seekg(0, std::ios::end);
		CHECK(stream->tellg() == static_cast<std::streampos>(SIZE));
		std::vector<char> data(10);
		stream->seekg(-5, std::ios::end);
		stream->read(data.data(), data.size());
		CHECK(stream->gcount() == 5);
		CHECK(stream->eof());
		stream->clear();
		stream->seekg(0);
		stream->read(data.data(), data.size());
		CHECK(stream->gcount() == 10 && IsContent(data, 0));
	}

	void EndsAtAReadError()
	{
		Reads reads;
		reads.failFrom = 1000;
		auto stream = OpenFake(reads);
		if (!stream)
			return;
		std::vector<char> data(100);
		stream->seekg(2000);
		stream->read(data.data(), data.size());
		CHECK(stream->gcount() == 0 && !stream->good());
	}

	void OpensNothingElse()
	{
		Reads reads;
		OpenFake(reads);
		CHECK(!RomMFiles::Open("romm://8/Other.wua"));
		RomMFiles::SetOpener(nullptr);
		CHECK(!RomMFiles::Open("romm://7/Game.wua"));
	}

	int s_frames = 0;

	void ReportsFrames()
	{
		RomMFiles::FrameShown();
		RomMFiles::SetFrameListener([] { s_frames++; });
		RomMFiles::FrameShown();
		RomMFiles::FrameShown();
		CHECK(s_frames == 2);
	}
} // namespace

int main()
{
	KeepsAnOpenerSetOnLoad();
	KnowsItsPaths();
	ReadsWhereItIsToldTo();
	ReadsOnInSmallSteps();
	KnowsItsSize();
	EndsAtAReadError();
	OpensNothingElse();
	ReportsFrames();
	std::puts(s_failures ? "FAILED" : "passed");
	return s_failures != 0;
}
