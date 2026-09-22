create table if not exists users (
    id              bigint          primary key,
    user_name       varchar(255)    not null default '',
    user_surname    varchar(255)    not null default '',
    password        varchar(255)    not null default '',
    email           varchar(255)    not null unique
);

create table if not exists messages (
    id				bigint			primary key,
    id_chat			bigint			not null,
    message_type	varchar(255)	not null,
    message_text	text			not null
);

create table if not exists chats (
    id				bigint			primary key,
    id_user			bigint			not null,
    chat_name		varchar(255)	not null
);

create sequence if not exists chat_seq start 1 increment 1;
create sequence if not exists message_seq start 1 increment 1;
create sequence if not exists user_seq start 1 increment 1;

-- Хранилище данных подключений (Метрика, Ads, …) + база знаний для RAG/tools
create sequence if not exists user_integration_seq start 1 increment 1;
create sequence if not exists integration_metric_seq start 1 increment 1;
create sequence if not exists kb_document_seq start 1 increment 1;

create table if not exists user_integrations (
    id              bigint          primary key,
    id_user         bigint          not null,
    source          varchar(64)     not null,
    display_name    varchar(255)    not null default '',
    status          varchar(32)     not null default 'connected',
    meta_json       text            not null default '{}',
    connected_at    timestamp       not null default now(),
    updated_at      timestamp       not null default now(),
    unique (id_user, source)
);

create table if not exists integration_metrics (
    id              bigint          primary key,
    id_user         bigint          not null,
    source          varchar(64)     not null,
    campaign_id     varchar(128),
    period_from     date,
    period_to       date,
    payload_json    text            not null,
    fetched_at      timestamp       not null default now()
);

create index if not exists idx_integration_metrics_user_source
    on integration_metrics (id_user, source, fetched_at desc);

create table if not exists kb_documents (
    id              bigint          primary key,
    id_user         bigint          not null,
    title           varchar(512)    not null default '',
    content         text            not null,
    source_ref      varchar(255)    not null default '',
    created_at      timestamp       not null default now()
);

create index if not exists idx_kb_documents_user
    on kb_documents (id_user, created_at desc);
