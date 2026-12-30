# ADOM TV

A remote-friendly Fire TV app for a household's own Stalker-portal subscription: live TV, a programme guide, news and sports hubs, movies, series, search, ratings and on-device recommendations.

**This repository contains no subscription, channels, account details or keys.** The account is transferred to the device separately and stored encrypted with the Android Keystore.

- `ui/home.html`: the whole interface (HTML, CSS and JavaScript)
- `src/`: Android code for the portal client, player, ratings and storage
- `tools/build_ratings.py`: builds `assets/ratings.bin` from IMDb's public datasets. The data is not included here because IMDb licenses it for personal, non-commercial use.
- `tools/match_logos.py`, `tools/pack_logos.py`: choose and shrink channel logos, using the public [iptv-org](https://github.com/iptv-org/database) database. The logos belong to their owners and are not included here.
- `tests/`: offline checks
- `build.sh`: builds and signs the app. It expects a local Android SDK and a private signing key, neither of which is included.

Ratings: information courtesy of [IMDb](https://www.imdb.com), used with permission. This product uses the TMDB API but is not endorsed or certified by TMDB.
