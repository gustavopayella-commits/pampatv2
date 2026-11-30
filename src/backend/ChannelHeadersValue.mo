import OQL "mo:caffeineai-oql";

module {
  // Nested record → single text column so `Channel` stays on the auto-derive path.
  public func _toRow(self : { userAgent : Text; referrer : Text }) : OQL.Value =
    #text(self.userAgent # " | " # self.referrer);
};
