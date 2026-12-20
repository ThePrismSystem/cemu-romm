#pragma once

#include <zarchive/zarchivereader.h>

#if BOOST_PLAT_ANDROID
#include "Common/android/FilesystemAndroid.h"
#endif // BOOST_PLAT_ANDROID

namespace ZArchiveHelpers
{
	inline ZArchiveReader* OpenReader(const fs::path& path)
	{
#if BOOST_PLAT_ANDROID
		if (FilesystemAndroid::IsContentUri(path))
		{
			auto stream = FilesystemAndroid::OpenStream(path);

			if (!stream)
				return nullptr;

			return ZArchiveReader::OpenFromStream(std::move(stream));
		}
#endif // BOOST_PLAT_ANDROID

		return ZArchiveReader::OpenFromFile(path);
	}
} // namespace ZArchiveHelpers
