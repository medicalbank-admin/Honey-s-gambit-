# Stockfish engine licensing and attribution

Honey's Gambit integrates the Android JNI bridge and Stockfish 19 source from
[chesswow/stockfish](https://github.com/chesswow/stockfish), pinned to commit
028e24b5d52bf652fba036084d9a7040d4020111. That repository identifies its engine
as Stockfish 19 based on official Stockfish tag sf_19
(commit edb0d9db6731067ec50ce619ff372b463bc4dd5d), with the NNUE network
nn-1a298aa575a0.nnue.

Stockfish is distributed under the GNU General Public License version 3 (GPL-3.0).
The bridge repository's COPYING and AUTHORS files, together with the complete
corresponding source and modifications, must be made available to recipients of
any distributed binary. This project must retain the GPL notices and provide
the complete source corresponding to the shipped engine. Review GPL obligations
before publishing the app through an app store.

The NNUE network is downloaded from the Stockfish test server on first analysis
and verified against the 12-character SHA-256 prefix in its filename. It is not
embedded in this repository or APK.
