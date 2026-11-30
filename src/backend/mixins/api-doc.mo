mixin () {
  public query func getApiDoc() : async Text {
    "# pampaTv Backend API\n" #
    "\n" #
    "pampaTv is a shared IPTV catalog with a multi-list model. One administrator loads one or more playlist lists — an uploaded M3U file, a remote M3U URL, or an Xtream Codes server — and every visitor reads the merged catalog with no account or sign-in. The admin PIN gates every mutation.\n" #
    "\n" #
    "## Access model\n" #
    "\n" #
    "- **Public reads** (query calls, no sign-in, no PIN): `getCatalogSummary`, `listPlaylists`, `listCategories`, `listChannels`, `getChannel`, `getEpgStatus`, `getChannelEpg`.\n" #
    "- **Admin writes** (update calls, PIN-gated): `savePlaylist`, `addM3uList`, `addXtreamList`, `refreshXtreamList`, `deleteList`, `changePin`, `refreshGuide`. Each verifies the PIN in the backend first and returns `#err(#invalidPin)` (or `#noGuide` for `refreshGuide`) when it is wrong.\n" #
    "- The default admin PIN is `1234`, seeded on first deploy. Only a hash is stored; the PIN is never returned by any query. Change it with `changePin(currentPin, newPin)`; the new PIN must be at least 4 characters.\n" #
    "- Xtream credentials (server URL, username, password) are stored server-side in a private map and are used only to call the Xtream API. They are never returned by any query and never appear in `ListInfo`.\n" #
    "\n" #
    "## Methods\n" #
    "\n" #
    "### Reads\n" #
    "- `getCatalogSummary() : CatalogSummary` — aggregate across all lists: `playlistName`, `hasPlaylistUrl`, `channelCount`, `categoryCount`, `listCount`, `hasGuide`, and `lastUpdated` (nanoseconds since epoch, optional).\n" #
    "- `listPlaylists() : [ListInfo]` — every list as a credential-free projection: `id`, `name`, `kind` (`#m3uFile` / `#m3uUrl` / `#xtream`), `channelCount`, `categoryCount`, `lastUpdated`, `serverUrl` (empty for non-Xtream lists), `status` (`#ready` / `#error`), `lastError`.\n" #
    "- `listCategories(listId : ?ListId) : [Category]` — categories with stable `id`, `listId`, `name`, `channelCount`; all lists when `listId` is null.\n" #
    "- `listChannels(categoryId : ?CategoryId, listId : ?ListId) : [Channel]` — channels filtered by optional category and/or list.\n" #
    "- `getChannel(id : ChannelId) : ?Channel` — one channel or null.\n" #
    "- `getEpgStatus() : EpgStatus` — `#noGuide` when no guide is configured or nothing parsed; otherwise `#guideAvailable { lastUpdated; programmeCount }`.\n" #
    "- `getChannelEpg(tvgId : Text) : EpgChannelResult` — `status` plus `epg` with `current` and `next` programmes relative to canister time, or `epg = null` when the channel has no programmes.\n" #
    "\n" #
    "### Admin writes\n" #
    "- `savePlaylist(pin, config) : AdminResult` — downloads the M3U URL, parses channels and categories, and creates or replaces the `#m3uUrl` list (reuses list id 0 when present). Best-effort refreshes the guide when `config.guideUrl` is set. Returns `#ok(summary)` or `#err`.\n" #
    "- `addM3uList(pin, name, channels : [ParsedChannel], guideUrl?, defaultUserAgent?, defaultReferrer?) : ListResult` — adds a new `#m3uFile` list from channels already parsed in the browser. Returns `#ok(listInfo)` or `#err`.\n" #
    "- `addXtreamList(pin, name, serverUrl, username, password) : ListResult` — validates the URL and credentials, fetches the server's channels, and adds a new `#xtream` list. Credentials are stored privately. Returns `#ok(listInfo)` or `#err`.\n" #
    "- `refreshXtreamList(pin, listId) : ListResult` — re-fetches an Xtream list's channels. On failure the list is marked `#error` with `lastError` and existing channels are kept. Returns `#ok(listInfo)` or `#err`.\n" #
    "- `deleteList(pin, listId) : PinResult` — removes a list and all its channels and categories. Returns `#ok` or `#err(#listNotFound)`.\n" #
    "- `changePin(currentPin, newPin) : PinResult` — `#ok` or `#err(#invalidPin)` / `#err(#parseFailed)`.\n" #
    "- `refreshGuide(pin) : EpgStatus` — re-downloads the configured guide; returns `#noGuide` on wrong PIN, missing guide URL, or failed/empty download.\n" #
    "\n" #
    "## Units and encoding\n" #
    "- Timestamps are signed nanoseconds since the Unix epoch (`Int`).\n" #
    "- List, channel and category ids are `Nat`. Channel and category ids are namespaced per list, so a second source cannot collide with the first; each channel and category carries its owning `listId`.\n" #
    "- Channels without a `group-title` go to the category `Sin categoría`.\n" #
    "- Each channel carries effective `headers { userAgent; referrer }`: per-channel `#EXTVLCOPT` values win, else list defaults, else app defaults.\n" #
    "\n" #
    "## Limits\n" #
    "- At most `maxLists` (20) lists in total across M3U file, M3U URL and Xtream; exceeding it returns `#tooManyLists`.\n" #
    "- At most `maxChannelsPerList` (10,000) channels per uploaded/URL M3U list; exceeding it returns `#tooLarge`.\n" #
    "- At most `maxXtreamChannels` (10,000) channels per Xtream server.\n" #
    "- Playlist, guide and Xtream response downloads are capped at 1,000,000 bytes each.\n" #
    "- Guide programmes are capped per channel.\n" #
    "\n" #
    "## Errors and retry safety\n" #
    "- `AdminError` variants: `#invalidPin`, `#invalidUrl`, `#downloadFailed`, `#parseFailed`, `#tooLarge`, `#emptyPlaylist`, `#invalidM3uContent`, `#invalidXtreamUrl`, `#xtreamAuthFailed`, `#xtreamUnreachable`, `#listNotFound`, `#tooManyLists`.\n" #
    "- The PIN is validated first on every admin write; a wrong PIN never mutates state.\n" #
    "- `savePlaylist` replaces the `#m3uUrl` list; `refreshXtreamList` replaces that list's channels; `changePin` sets the new PIN — all idempotent in effect.\n" #
    "- `addM3uList` and `addXtreamList` create a new list each call; retrying after a success creates a duplicate list, so only retry after an error.\n" #
    "- `deleteList` is idempotent in effect: deleting an already-removed list returns `#err(#listNotFound)` and changes nothing.\n" #
    "- `#noGuide` is a normal state, not an error: the UI should show a clear notice instead of an empty guide.\n" #
    "\n" #
    "## Gotchas\n" #
    "- M3U files are parsed in the browser and sent to `addM3uList` as `ParsedChannel` arrays, avoiding upload-size and phone-memory limits; the backend validates the parsed content and rejects invalid input with `#invalidM3uContent`.\n" #
    "- Xtream credentials are never exposed; the public `ListInfo` projection carries only `serverUrl`, never the username or password."
  };
};
