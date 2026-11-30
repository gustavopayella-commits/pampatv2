import AccessControl "mo:caffeineai-authorization/access-control";
import MixinAuthorization "mo:caffeineai-authorization/MixinAuthorization";
import Expose "mo:caffeineai-oql/Expose";
import Entity "mo:caffeineai-oql/Entity";
import ArrayEntity "mo:caffeineai-oql/ArrayEntity";
import RecordValue "mo:caffeineai-oql/RecordValue";
import NatValue "mo:caffeineai-oql/NatValue";
import TextValue "mo:caffeineai-oql/TextValue";
import IntValue "mo:caffeineai-oql/IntValue";
import ChannelHeadersValue "ChannelHeadersValue";
import ListKindValue "ListKindValue";
import ListStatusValue "ListStatusValue";
import OutCall "mo:caffeineai-http-outcalls/outcall";
import Map "mo:core/Map";
import Catalog "types/catalog";
import Epg "types/epg";
import CatalogApi "mixins/catalog-api";
import EpgApi "mixins/epg-api";
import XtreamApi "mixins/xtream-api";
import ApiDocMixin "mixins/api-doc";

actor {
  let accessControlState : AccessControl.AccessControlState;
  include MixinAuthorization(accessControlState, null);

  let catalogState : Catalog.CatalogState;
  let epgState : Epg.EpgState;
  // Admin-only Xtream credentials, keyed by list id. Never returned publicly.
  let xtreamCredentials : Map.Map<Catalog.ListId, Catalog.XtreamCredentials>;

  public query func transform(input : OutCall.TransformationInput) : async OutCall.TransformationOutput {
    OutCall.transform(input);
  };

  include CatalogApi(catalogState, epgState, transform);
  include EpgApi(catalogState, epgState, transform);
  include XtreamApi(catalogState, xtreamCredentials, transform);
  include ApiDocMixin();

  include Expose({
    entities = [
      catalogState.channels.toEntity<Catalog.Channel>("channel", "Channel", "id")
        .sample({
          id = 0;
          listId = 0;
          name = "";
          tvgId = "";
          logo = "";
          categoryId = 0;
          categoryName = "";
          url = "";
          headers = { userAgent = ""; referrer = "" };
        })
        .public_()
        .build(),
      catalogState.categories.toEntity<Catalog.Category>("category", "Category", "id")
        .sample({ id = 0; listId = 0; name = ""; channelCount = 0 })
        .public_()
        .build(),
      // Public, credential-free projection of every list. `ListInfo` is
      // structurally identical to `PlaylistList` and never carries Xtream
      // credentials (those live only in `xtreamCredentials`).
      catalogState.lists.toEntity<Catalog.ListInfo>("list", "ListInfo", "id")
        .sample({
          id = 0;
          name = "";
          kind = #m3uFile;
          channelCount = 0;
          categoryCount = 0;
          lastUpdated = ?0;
          serverUrl = "";
          status = #ready;
          lastError = null;
        })
        .public_()
        .build(),
    ];
  });
};
