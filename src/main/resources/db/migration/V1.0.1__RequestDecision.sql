alter table if exists request
    add column if not exists decision char(1);

