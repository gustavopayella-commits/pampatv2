import type { Principal } from "@icp-sdk/core/principal";
export interface Some<T> {
    __kind__: "Some";
    value: T;
}
export interface None {
    __kind__: "None";
}
export type Option<T> = Some<T> | None;
export type AdminError = {
    __kind__: "xtreamAuthFailed";
    xtreamAuthFailed: string;
} | {
    __kind__: "invalidXtreamUrl";
    invalidXtreamUrl: string;
} | {
    __kind__: "tooLarge";
    tooLarge: string;
} | {
    __kind__: "invalidM3uContent";
    invalidM3uContent: string;
} | {
    __kind__: "parseFailed";
    parseFailed: string;
} | {
    __kind__: "tooManyLists";
    tooManyLists: bigint;
} | {
    __kind__: "invalidPin";
    invalidPin: null;
} | {
    __kind__: "invalidUrl";
    invalidUrl: string;
} | {
    __kind__: "xtreamUnreachable";
    xtreamUnreachable: string;
} | {
    __kind__: "downloadFailed";
    downloadFailed: string;
} | {
    __kind__: "emptyPlaylist";
    emptyPlaylist: null;
} | {
    __kind__: "listNotFound";
    listNotFound: ListId;
};
export type AdminResult = {
    __kind__: "ok";
    ok: CatalogSummary;
} | {
    __kind__: "err";
    err: AdminError;
};
export interface CatalogSummary {
    hasGuide: boolean;
    channelCount: bigint;
    lastUpdated?: Timestamp;
    listCount: bigint;
    hasPlaylistUrl: boolean;
    categoryCount: bigint;
    playlistName: string;
}
export interface Category {
    id: CategoryId;
    name: string;
    channelCount: bigint;
    listId: ListId;
}
export type CategoryId = bigint;
export interface Cell {
    value: Value;
    name: string;
}
export interface Channel {
    id: ChannelId;
    url: string;
    categoryId: CategoryId;
    tvgId: string;
    categoryName: string;
    logo: string;
    name: string;
    headers: ChannelHeaders;
    listId: ListId;
}
export interface ChannelEpg {
    channelTvgId: string;
    next?: EpgProgramme;
    current?: EpgProgramme;
}
export interface ChannelHeaders {
    referrer: string;
    userAgent: string;
}
export type ChannelId = bigint;
export interface EpgChannelResult {
    epg?: ChannelEpg;
    status: EpgStatus;
}
export interface EpgProgramme {
    title: string;
    channelTvgId: string;
    stop: Timestamp;
    description: string;
    start: Timestamp;
}
export type EpgStatus = {
    __kind__: "noGuide";
    noGuide: null;
} | {
    __kind__: "guideAvailable";
    guideAvailable: {
        lastUpdated: Timestamp;
        programmeCount: bigint;
    };
};
export type Error_ = {
    __kind__: "FrontendOriginsNotConfigured";
    FrontendOriginsNotConfigured: null;
} | {
    __kind__: "MixedSsoSources";
    MixedSsoSources: {
        otherKeys: Array<string>;
        ssoKeys: Array<string>;
    };
} | {
    __kind__: "Stale";
    Stale: {
        ageNs: bigint;
    };
} | {
    __kind__: "MalformedCandid";
    MalformedCandid: null;
} | {
    __kind__: "AmbiguousAttribute";
    AmbiguousAttribute: {
        field: string;
        sources: Array<string>;
    };
} | {
    __kind__: "NoAttributes";
    NoAttributes: null;
} | {
    __kind__: "UnknownNonce";
    UnknownNonce: null;
} | {
    __kind__: "UntrustedSsoSource";
    UntrustedSsoSource: {
        domain: string;
    };
} | {
    __kind__: "MissingField";
    MissingField: string;
} | {
    __kind__: "FrontendOriginMismatch";
    FrontendOriginMismatch: {
        got: string;
        expected: Array<string>;
    };
};
export interface HttpHeader {
    value: string;
    name: string;
}
export interface HttpRequestResult {
    status: bigint;
    body: Uint8Array;
    headers: Array<HttpHeader>;
}
export type ListId = bigint;
export interface ListInfo {
    id: ListId;
    status: ListStatus;
    kind: ListKind;
    name: string;
    channelCount: bigint;
    lastUpdated?: Timestamp;
    serverUrl: string;
    categoryCount: bigint;
    lastError?: string;
}
export type ListResult = {
    __kind__: "ok";
    ok: ListInfo;
} | {
    __kind__: "err";
    err: AdminError;
};
export interface ParsedChannel {
    url: string;
    tvgId: string;
    referrer?: string;
    logo: string;
    name: string;
    groupTitle: string;
    userAgent?: string;
}
export type PinResult = {
    __kind__: "ok";
    ok: null;
} | {
    __kind__: "err";
    err: AdminError;
};
export interface PlaylistConfig {
    defaultReferrer?: string;
    playlistUrl: string;
    defaultUserAgent?: string;
    guideUrl?: string;
    playlistName: string;
}
export interface Result {
    hasMore: boolean;
    rows: Array<Array<Cell>>;
}
export type Result__1 = {
    __kind__: "ok";
    ok: null;
} | {
    __kind__: "err";
    err: Error_;
};
export type Timestamp = bigint;
export interface TransformationInput {
    context: Uint8Array;
    response: HttpRequestResult;
}
export interface TransformationOutput {
    status: bigint;
    body: Uint8Array;
    headers: Array<HttpHeader>;
}
export type Value = {
    __kind__: "int";
    int: bigint;
} | {
    __kind__: "nat";
    nat: bigint;
} | {
    __kind__: "float";
    float: number;
} | {
    __kind__: "bool";
    bool: boolean;
} | {
    __kind__: "null";
    null: null;
} | {
    __kind__: "text";
    text: string;
};
export enum ListKind {
    xtream = "xtream",
    m3uUrl = "m3uUrl",
    m3uFile = "m3uFile"
}
export enum ListStatus {
    error = "error",
    ready = "ready"
}
export enum UserRole {
    admin = "admin",
    user = "user",
    guest = "guest"
}
export interface backendInterface {
    addM3uList(pin: string, name: string, channels: Array<ParsedChannel>, guideUrl: string | null, defaultUserAgent: string | null, defaultReferrer: string | null): Promise<ListResult>;
    addXtreamList(pin: string, name: string, serverUrl: string, username: string, password: string): Promise<ListResult>;
    assignCallerUserRole(user: Principal, role: UserRole): Promise<void>;
    changePin(currentPin: string, newPin: string): Promise<PinResult>;
    deleteList(pin: string, listId: ListId): Promise<PinResult>;
    verifyAdminPin(pin: string): Promise<PinResult>;
    execute(qJson: string): Promise<Result>;
    getApiDoc(): Promise<string>;
    getCallerUserRole(): Promise<UserRole>;
    getCatalogSummary(): Promise<CatalogSummary>;
    getChannel(id: ChannelId): Promise<Channel | null>;
    getChannelEpg(tvgId: string): Promise<EpgChannelResult>;
    getEpgStatus(): Promise<EpgStatus>;
    isCallerAdmin(): Promise<boolean>;
    listCategories(listId: ListId | null): Promise<Array<Category>>;
    listChannels(categoryId: CategoryId | null, listId: ListId | null): Promise<Array<Channel>>;
    listPlaylists(): Promise<Array<ListInfo>>;
    refreshGuide(pin: string): Promise<EpgStatus>;
    refreshXtreamList(pin: string, listId: ListId): Promise<ListResult>;
    savePlaylist(pin: string, config: PlaylistConfig): Promise<AdminResult>;
    schema(): Promise<string>;
    transform(input: TransformationInput): Promise<TransformationOutput>;
}
