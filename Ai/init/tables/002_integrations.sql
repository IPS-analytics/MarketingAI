-- Применить на Render Postgres, если init.sql уже был выполнен ранее:
-- psql $DATABASE_URL -f Ai/init/tables/002_integrations.sql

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
