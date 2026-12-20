// RomM: hooks the RomM kit's streaming into Cemu when the native library loads. The kit's own JNI
// (RomMJni.cpp) creates the engine; files are read through it once it exists.

#include "Cafe/IOSU/PDM/iosu_pdm.h"
#include "Cafe/TitleList/TitleInfo.h"
#include "Common/android/RomMFiles.h"
#include "config/CemuConfig.h"
#include "JNIUtils.h"
#include "RomMEngine.h"

namespace
{
	class StreamedFile : public RomMFiles::File
	{
	  public:
		explicit StreamedFile(std::unique_ptr<RomM::OpenFile> file) : m_file(std::move(file)) {}

		uint64_t GetSize() const override
		{
			return m_file->Size();
		}

		size_t ReadAt(uint64_t offset, void* data, size_t length) override
		{
			return m_file->Read(offset, static_cast<uint8_t*>(data), length);
		}

	  private:
		std::unique_ptr<RomM::OpenFile> m_file;
	};

	struct InstallOnLoad
	{
		InstallOnLoad()
		{
			RomMFiles::SetOpener([](const std::string& path) -> std::unique_ptr<RomMFiles::File> {
				auto file = RomM::OpenFile::Open(path);
				return file ? std::make_unique<StreamedFile>(std::move(file)) : nullptr;
			});
			RomMFiles::SetFrameListener(RomM::FrameShown);
		}
	} s_installOnLoad;
} // namespace

extern "C" [[maybe_unused]] JNIEXPORT jobject JNICALL
Java_info_cemu_cemu_nativeinterface_NativeRomM_readTitle(JNIEnv* env, [[maybe_unused]] jclass clazz, jstring path)
{
	TitleInfo title{fs::path(JNIUtils::FromJString(env, path))};
	if (!title.IsValid())
		return nullptr;
	jclass titleClass = env->FindClass("info/cemu/cemu/nativeinterface/NativeRomM$Title");
	jmethodID constructor = env->GetMethodID(titleClass, "<init>", "(JSI)V");
	return env->NewObject(
		titleClass,
		constructor,
		static_cast<jlong>(title.GetAppTitleId()),
		static_cast<jshort>(title.GetAppTitleVersion()),
		static_cast<jint>(title.GetMetaRegion()));
}

extern "C" [[maybe_unused]] JNIEXPORT jobject JNICALL
Java_info_cemu_cemu_nativeinterface_NativeRomM_getTitleStats(JNIEnv* env, [[maybe_unused]] jclass clazz, jlong titleId)
{
	iosu::pdm::GameListStat stat{};
	iosu::pdm::GetStatForGamelist(titleId, stat);
	const bool wasPlayed = stat.last_played.year != 0;
	jclass statsClass = env->FindClass("info/cemu/cemu/nativeinterface/NativeRomM$TitleStats");
	jmethodID constructor = env->GetMethodID(statsClass, "<init>", "(ZSSSI)V");
	return env->NewObject(
		statsClass,
		constructor,
		static_cast<jboolean>(GetConfig().IsGameListFavorite(titleId)),
		static_cast<jshort>(stat.last_played.year),
		static_cast<jshort>(wasPlayed ? stat.last_played.month + 1 : 0),
		static_cast<jshort>(stat.last_played.day),
		static_cast<jint>(stat.numMinutesPlayed));
}
