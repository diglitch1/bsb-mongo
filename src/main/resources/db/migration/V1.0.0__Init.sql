
create sequence profile_seq start with 1 increment by 50;

create sequence request_seq start with 1 increment by 50;

create sequence users_seq start with 1 increment by 50;

create table profile (
                         freezer_id bigint,
                         id bigint not null,
                         user_id bigint,
                         redirect varchar(255),
                         primary key (id)
);

create table profile_matches (
                                 match_type smallint check (match_type between 0 and 1),
                                 profile_id bigint not null,
                                 pattern bytea
);

create table request (
                         match_type smallint check (match_type between 0 and 1),
                         id bigint not null,
                         receiver_id bigint,
                         sender_id bigint,
                         set_id bigint,
                         dtype varchar(31) not null,
                         reason varchar(255),
                         url varchar(255),
                         pattern bytea,
                         primary key (id)
);

create table users (
                       id bigint not null,
                       username varchar(255),
                       primary key (id)
);

alter table if exists profile
    add constraint FKProfileFreezer
    foreign key (freezer_id)
    references users;

alter table if exists profile
    add constraint FKProfileUser
    foreign key (user_id)
    references users;

alter table if exists profile_matches
    add constraint FKProfileMatchesProfile
    foreign key (profile_id)
    references profile;

alter table if exists request
    add constraint FKRequestReceiver
    foreign key (receiver_id)
    references users;

alter table if exists request
    add constraint FKRequestSender
    foreign key (sender_id)
    references users;

alter table if exists request
    add constraint FKRequestSet
    foreign key (set_id)
    references profile;
