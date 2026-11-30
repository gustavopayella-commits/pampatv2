module {
  // Signed nanosecond timestamp from Time.now().
  public type Timestamp = Int;

  // Stable identifier for a channel, unique across all lists (namespaced per list).
  public type ChannelId = Nat;

  // Stable identifier for a category, unique across all lists (namespaced per list).
  public type CategoryId = Nat;

  // Stable identifier for a playlist list (M3U file, M3U URL or Xtream server).
  public type ListId = Nat;

  // Default admin PIN used on first deploy. The admin can change it with the current PIN.
  public let defaultAdminPin : Text = "1234";

  // Default IPTV player headers applied when neither the channel nor the playlist defines them.
  public let defaultUserAgent : Text = "VLC/3.0.18 LibVLC/3.0.18";
  public let defaultReferrer : Text = "https://pampatv.local/";

  // Hard limits for playlist and guide downloads / parsing.
  public let maxPlaylistBytes : Nat64 = 1_000_000;
  public let maxGuideBytes : Nat64 = 1_000_000;
  public let maxChannels : Nat = 10_000;
  public let maxProgrammesPerChannel : Nat = 500;

  // Multi-list limits.
  // Maximum number of playlist lists (M3U file, M3U URL and Xtream combined).
  public let maxLists : Nat = 20;
  // Maximum channels accepted from a single uploaded/URL M3U list.
  public let maxChannelsPerList : Nat = 10_000;
  // Maximum channels accepted from a single Xtream server.
  public let maxXtreamChannels : Nat = 10_000;
  // Maximum bytes accepted for an Xtream API response body.
  public let maxXtreamResponseBytes : Nat64 = 1_000_000;
};
