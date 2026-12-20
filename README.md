# This fork: Cemu RomM

Cemu RomM adds [RomM](https://github.com/rommapp/romm) to the Android port of Cemu. Sign in to your RomM server under Settings > RomM, and the Wii U games in your RomM library show up beside the ones on the device. A game streams through [RomM-On-Demand](https://github.com/ThePrismSystem/RomM-On-Demand) while you play, so it starts before all of it has arrived.

- It plays `.wua`, `.wud`, `.wux`, `.iso` and `.wuhb` files. Games that are a folder of files in RomM don't show up. Encrypted discs need your own `keys.txt`, as always in Cemu.
- What was downloaded stays in a cache, and the next start uses that.
- A game that is both on the device and in RomM shows once, as the local copy.
- RomM has no title IDs, so Cemu reads a game's ID when you first start it. Until then, its game profile and the favorite setting are turned off.
- Saves sync with RomM, for games on the device too. RomM's save comes down before the game starts and the device's save goes up when you quit. When RomM has a save this device hasn't seen, you pick which one to play with; "RomM saves" in a game's menu opens the same choice at any time.
- Updates and DLC in RomM's "update" and "dlc" folders of a game are used if they are one of the files above.
- "Show RomM Streaming Stats" in the RomM settings shows the download speed and how much of the game is cached.

It installs beside Cemu as its own app (`io.github.theprismsystem.cemuromm`). Release tags name the version of Cemu's Android port they are based on, such as `0.5-romm.1`. Please don't report problems with this fork to Cemu.

Other apps can start a game in RomM by its file ID, with `romm://<file ID>/<name>` as the address.

To build it you need the Android SDK with NDK 29.0.14206865 and CMake 3.31.6, Java 21, Ninja and gettext:

```sh
git submodule update --init --recursive
dependencies/RomM-On-Demand/android/build-libromm.sh arm64-v8a src/android/romm/sdk
dependencies/vcpkg/bootstrap-vcpkg.sh
export VCPKG_ROOT="$PWD/dependencies/vcpkg"
cd src/android
./gradlew :app:assembleRelease
```

Cemu's files keep their license, the Mozilla Public License 2.0. The RomM kit is under the GNU GPL, version 2 or later, and so is the app as a whole.

# **Cemu - Android Port (Wii U Emulator)**

This is the Android port of **Cemu**, a Wii U emulator written in C/C++.
It is still early and experimental. Stability, performance, and features are not guaranteed, and some functionality may be missing compared to the desktop version.

There is no timeline for when this port will be finished or when new features will be implemented.

**Please do not open issues or pull requests yet.**
Development is ongoing, and contributions will be welcome once the project is more stable.

For general information about Cemu, see the [official website](https://cemu.info) and [main repository](https://github.com/cemu-project/Cemu).

## License
Cemu is licensed under [Mozilla Public License 2.0](/LICENSE.txt). Exempt from this are all files in the dependencies directory for which the licenses of the original code apply as well as some individual files in the src folder, as specified in those file headers respectively.
