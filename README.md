# Ultima Moonring

A standalone launcher and shell: choose one of four keyboard packs (Fenrir, Delta, Alpha, Lycan).

**Status:** Moonring 1 has the Throne Room, howls, pack verification and reset. The packs' keys
are not built into the shell yet.

## Layout

    app/src/main/assets/packs/manifest.json   pack list, stats and file hashes
    app/src/main/assets/packs/<id>/           themes and howl, one folder per pack
    app/src/main/java/.../Pack.kt             manifest schema
    app/src/main/java/.../PackStore.kt        verify, unpack, purge, lock
    app/src/main/java/.../Ring.kt             carousel angles and howl cooldown
    app/src/main/java/.../ThroneRoomActivity.kt
    app/src/main/java/.../PackHomeActivity.kt Purge & Re-Oath
    app/src/main/java/.../ShellImeService.kt  the shared keyboard entry point

In app storage, `files/packs/` holds only the sworn pack; `files/lexicon/` is reserved for the
shared word list and is never purged.

An installed APK cannot delete its own assets, so unselected packs stay inside the APK file.
Shrinking the install would need one APK per pack.
