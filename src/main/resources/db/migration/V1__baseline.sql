-- Baseline: the schema as Hibernate generated it from the entities before Flyway was introduced
-- (generated with SchemaDdlExportTool, MySQL 8 dialect).
--
-- Existing databases that were built with ddl-auto=update are NOT re-created from this file:
-- spring.flyway.baseline-on-migrate marks them as version 1 and only later migrations run.
-- Fresh databases run this file first.

    create table bookmark (
        is_activated bit not null,
        is_deleted bit not null,
        created_by bigint not null,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        question_id bigint not null,
        tenant_id bigint not null,
        user_id bigint not null,
        uuid varchar(255) not null,
        primary key (id)
    ) engine=InnoDB;

    create table bookmark_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into bookmark_seq ( next_val ) values ( 1 );

    create table category (
        is_activated bit not null,
        is_deleted bit not null,
        created_by bigint not null,
        created_date datetime(6) not null,
        id bigint not null,
        language_id bigint,
        last_modified_by bigint,
        last_modified_date datetime(6),
        parent_id bigint,
        tenant_id bigint not null,
        name varchar(100) not null,
        slug varchar(150) not null,
        description varchar(255),
        image_url varchar(255),
        uuid varchar(255) not null,
        primary key (id)
    ) engine=InnoDB;

    create table category_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into category_seq ( next_val ) values ( 1 );

    create table daily_quiz_questions (
        display_order integer not null,
        daily_quiz_id bigint not null,
        id bigint not null,
        question_id bigint not null,
        primary key (id)
    ) engine=InnoDB;

    create table daily_quiz_questions_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into daily_quiz_questions_seq ( next_val ) values ( 1 );

    create table daily_quiz_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into daily_quiz_seq ( next_val ) values ( 1 );

    create table daily_quiz (
        is_activated bit not null,
        is_deleted bit not null,
        quiz_date date not null,
        created_by bigint not null,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        tenant_id bigint not null,
        uuid varchar(255) not null,
        primary key (id)
    ) engine=InnoDB;

    create table file_upload_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into file_upload_seq ( next_val ) values ( 1 );

    create table file_upload (
        is_activated bit not null,
        is_deleted bit not null,
        purpose tinyint,
        size integer,
        created_by bigint not null,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        cloudinary_public_id varchar(255),
        file_url varchar(255),
        mime_type varchar(255),
        original_name varchar(255),
        uuid varchar(255) not null,
        primary key (id)
    ) engine=InnoDB;

    create table grading_criteria (
        is_activated bit not null,
        is_deleted bit not null,
        score decimal(38,2) not null,
        created_by bigint not null,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        written_answer_config_id bigint not null,
        description TEXT not null,
        title varchar(255) not null,
        uuid varchar(255) not null,
        primary key (id)
    ) engine=InnoDB;

    create table grading_criteria_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into grading_criteria_seq ( next_val ) values ( 1 );

    create table grading_criterion_keywords (
        grading_criterion_id bigint not null,
        keyword varchar(255)
    ) engine=InnoDB;

    create table language (
        is_activated bit not null,
        is_deleted bit not null,
        code varchar(6) not null,
        created_by bigint not null,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        tenant_id bigint not null,
        name varchar(100) not null,
        uuid varchar(255) not null,
        primary key (id)
    ) engine=InnoDB;

    create table language_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into language_seq ( next_val ) values ( 1 );

    create table leaderboard_entry_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into leaderboard_entry_seq ( next_val ) values ( 1 );

    create table leaderboard_entry (
        is_activated bit not null,
        is_deleted bit not null,
        rank_position integer,
        score decimal(6,2),
        category_id bigint,
        created_by bigint not null,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        tenant_id bigint not null,
        user_id bigint not null,
        weekly_quiz_id bigint,
        uuid varchar(255) not null,
        leaderboard_type enum ('CATEGORY','GLOBAL','WEEKLY') not null,
        primary key (id)
    ) engine=InnoDB;

    create table lesson (
        completion_time integer not null,
        is_activated bit not null,
        is_deleted bit not null,
        is_premium bit not null,
        position integer not null,
        category_id bigint not null,
        created_by bigint not null,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        tenant_id bigint not null,
        title varchar(255) not null,
        uuid varchar(255) not null,
        content LONGTEXT not null,
        primary key (id)
    ) engine=InnoDB;

    create table lesson_questions (
        display_order integer not null,
        id bigint not null,
        lesson_id bigint not null,
        question_id bigint not null,
        primary key (id)
    ) engine=InnoDB;

    create table lesson_questions_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into lesson_questions_seq ( next_val ) values ( 1 );

    create table lesson_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into lesson_seq ( next_val ) values ( 1 );

    create table permissions (
        created_date datetime(6) not null,
        id bigint not null,
        code varchar(100) not null,
        description varchar(255) not null,
        uuid varchar(255) not null,
        level enum ('PLATFORM','TENANT') not null,
        primary key (id)
    ) engine=InnoDB;

    create table permissions_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into permissions_seq ( next_val ) values ( 1 );

    create table question (
        is_activated bit not null,
        is_deleted bit not null,
        category_id bigint not null,
        created_by bigint not null,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        tenant_id bigint not null,
        image_url varchar(256),
        explanation varchar(512),
        question_text TEXT not null,
        uuid varchar(255) not null,
        difficulty_level enum ('EASY','EXPERT','HARD','MEDIUM') not null,
        question_type enum ('ESSAY','MCQ','STRUCTURAL','TRUE_OR_FALSE') not null,
        primary key (id)
    ) engine=InnoDB;

    create table question_option_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into question_option_seq ( next_val ) values ( 1 );

    create table question_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into question_seq ( next_val ) values ( 1 );

    create table question_option (
        correct bit not null,
        is_activated bit not null,
        is_deleted bit not null,
        created_by bigint not null,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        question_id bigint not null,
        image_url varchar(256),
        option_text varchar(256) not null,
        uuid varchar(255) not null,
        primary key (id)
    ) engine=InnoDB;

    create table quiz_session_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into quiz_session_seq ( next_val ) values ( 1 );

    create table quiz_session (
        correct_answers integer not null,
        duration_seconds integer,
        is_activated bit not null,
        is_deleted bit not null,
        score_percentage decimal(5,2),
        total_questions integer not null,
        xp_earned integer not null,
        category_id bigint,
        completed_at datetime(6),
        created_by bigint not null,
        created_date datetime(6) not null,
        daily_quiz_id bigint,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        started_at datetime(6) not null,
        tenant_id bigint,
        user_id bigint,
        weekly_quiz_id bigint,
        uuid varchar(255) not null,
        session_type enum ('DAILY','TRAINING','WEEKLY') not null,
        primary key (id)
    ) engine=InnoDB;

    create table refresh_tokens (
        revoked bit not null,
        created_at datetime(6) not null,
        expires_at datetime(6) not null,
        id bigint not null auto_increment,
        user_id bigint not null,
        token_hash varchar(64) not null,
        primary key (id)
    ) engine=InnoDB;

    create table role_permissions (
        permission_id bigint not null,
        role_id bigint not null
    ) engine=InnoDB;

    create table roles (
        is_deleted bit not null,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_date datetime(6),
        tenant_id bigint,
        description varchar(255),
        name varchar(255) not null,
        uuid varchar(255) not null,
        level enum ('PLATFORM','TENANT') not null,
        primary key (id)
    ) engine=InnoDB;

    create table roles_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into roles_seq ( next_val ) values ( 1 );

    create table staff (
        id bigint not null,
        position_name varchar(255),
        primary key (id)
    ) engine=InnoDB;

    create table students (
        level integer not null,
        streak_days integer not null,
        xp integer not null,
        id bigint not null,
        username varchar(50) not null,
        refer_code varchar(255),
        subscription_type enum ('FREE'),
        primary key (id)
    ) engine=InnoDB;

    create table tenants (
        is_active bit not null,
        created_date datetime(6) not null,
        id bigint not null auto_increment,
        last_modified_date datetime(6),
        phone varchar(30),
        uuid varchar(36) not null,
        exam_focus varchar(50),
        slug varchar(80) not null,
        country varchar(100),
        email varchar(150),
        name varchar(150) not null,
        description varchar(500),
        logo_url varchar(255),
        primary key (id)
    ) engine=InnoDB;

    create table tokens (
        created_at datetime(6),
        expires_at datetime(6),
        id_token bigint not null,
        user_id bigint not null,
        validated_at datetime(6),
        token varchar(255),
        purpose enum ('ACCOUNT_ACTIVATION','PASSWORD_RESET') not null,
        primary key (id_token)
    ) engine=InnoDB;

    create table tokens_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into tokens_seq ( next_val ) values ( 1 );

    create table user_lesson_progress (
        completed_at datetime(6) not null,
        id bigint not null,
        lesson_id bigint not null,
        user_id bigint not null,
        primary key (id)
    ) engine=InnoDB;

    create table user_lesson_progress_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into user_lesson_progress_seq ( next_val ) values ( 1 );

    create table user_question_stats (
        attempts integer not null,
        average_time_sec decimal(6,2),
        correct_attempts integer not null,
        mastery_score decimal(5,4),
        sm2_easiness decimal(4,2),
        sm2_interval integer,
        sm2_repetitions integer,
        created_at datetime(6) not null,
        id bigint not null,
        last_attempted_at datetime(6),
        next_review_at datetime(6),
        question_id bigint not null,
        tenant_id bigint not null,
        updated_at datetime(6) not null,
        user_id bigint not null,
        primary key (id)
    ) engine=InnoDB;

    create table user_question_stats_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into user_question_stats_seq ( next_val ) values ( 1 );

    create table user_roles (
        role_id bigint not null,
        user_id bigint not null
    ) engine=InnoDB;

    create table users (
        account_locked bit not null,
        is_deleted bit not null,
        created_by bigint,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        tenant_id bigint,
        email varchar(150) not null,
        avatar_url varchar(255),
        date_of_birth varchar(255),
        firstname varchar(255),
        lastname varchar(255),
        password varchar(255) not null,
        uuid varchar(255) not null,
        primary key (id)
    ) engine=InnoDB;

    create table users_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into users_seq ( next_val ) values ( 1 );

    create table weekly_quiz_questions (
        display_order integer not null,
        id bigint not null,
        question_id bigint not null,
        weekly_quiz_id bigint not null,
        primary key (id)
    ) engine=InnoDB;

    create table weekly_quiz_questions_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into weekly_quiz_questions_seq ( next_val ) values ( 1 );

    create table weekly_quiz_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into weekly_quiz_seq ( next_val ) values ( 1 );

    create table weekly_quiz (
        is_activated bit not null,
        is_deleted bit not null,
        week_start date not null,
        created_by bigint not null,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        tenant_id bigint not null,
        uuid varchar(255) not null,
        primary key (id)
    ) engine=InnoDB;

    create table written_answer_configs (
        is_activated bit not null,
        is_deleted bit not null,
        max_score decimal(38,2) not null,
        minimum_score_threshold float(53),
        created_by bigint not null,
        created_date datetime(6) not null,
        id bigint not null,
        last_modified_by bigint,
        last_modified_date datetime(6),
        question_id bigint not null,
        reference_answer TEXT not null,
        uuid varchar(255) not null,
        grading_strategy enum ('AI','EXACT_MATCH','KEYWORD_MATCH','RUBRIC','SEMANTIC_SIMILARITY') not null,
        primary key (id)
    ) engine=InnoDB;

    create table written_answer_configs_seq (
        next_val bigint
    ) engine=InnoDB;

    insert into written_answer_configs_seq ( next_val ) values ( 1 );

    alter table bookmark 
       add constraint UKf77usr0wtyf1gbau6e66lnsta unique (uuid);

    alter table category 
       add constraint UK31skolwu2k0hjbuy675bv33po unique (uuid);

    alter table daily_quiz_questions 
       add constraint UKdax7ppkh8nnrvxnkydiadw1bv unique (daily_quiz_id, display_order);

    alter table daily_quiz 
       add constraint UKtblig9xrclnh1v98ccy5bq3b0 unique (uuid);

    alter table file_upload 
       add constraint UKp0b0gl5twm1p91j6ewcdhu56y unique (uuid);

    alter table grading_criteria 
       add constraint UKmvd1s9s2e1ulumjlr0pp44t27 unique (uuid);

    alter table grading_criterion_keywords 
       add constraint UKg7uxu203uwcd0vmqwulwxtugy unique (grading_criterion_id, keyword);

    alter table language 
       add constraint UK66itlqyf0m70kl1ty9fjlvqfu unique (uuid);

    alter table leaderboard_entry 
       add constraint UKa6f1rj3s7u3aeu02gliuniulf unique (uuid);

    alter table lesson 
       add constraint UK93gdsr32ij4syebe3o5rnbfh3 unique (category_id, position);

    alter table lesson 
       add constraint UKn4ddabyj5o654bvcffk7to27l unique (uuid);

    alter table lesson_questions 
       add constraint UKhbv4pusn6a5q0orqqs6998gyx unique (lesson_id, display_order);

    alter table permissions 
       add constraint UK7lcb6glmvwlro3p2w2cewxtvd unique (code);

    alter table permissions 
       add constraint UKmug20mqe28teu37x7b2equ6ds unique (uuid);

    alter table question 
       add constraint UK2e56bvolny4xsvkxy9m6fj8u unique (uuid);

    alter table question_option 
       add constraint UKn31tlij547f2uky3u6b8nuaey unique (uuid);

    alter table quiz_session 
       add constraint UKs95iyhhlsg8c2qywgaotkcs06 unique (uuid);

    alter table refresh_tokens 
       add constraint UKo2mlirhldriil2y7krapq4frt unique (token_hash);

    alter table roles 
       add constraint UKsuwu1b9alcy0oj4j3g6apo8a4 unique (name, tenant_id);

    alter table roles 
       add constraint UKbdys1vaxs0jqndxmixeragus8 unique (uuid);

    alter table tenants 
       add constraint UKjg4u6n2bb988p9exn1fbtjfp0 unique (uuid);

    alter table tenants 
       add constraint UKkn82rs0p55luybrg4n7x7di8 unique (slug);

    alter table user_lesson_progress 
       add constraint UKqtk0f3koh1fjn49jfeu9mdcy0 unique (user_id, lesson_id);

    create index idx_uqs_tenant 
       on user_question_stats (tenant_id);

    create index idx_uqs_review 
       on user_question_stats (tenant_id, user_id, next_review_at);

    create index idx_uqs_mastery 
       on user_question_stats (tenant_id, user_id, mastery_score);

    alter table user_question_stats 
       add constraint uq_user_question_tenant unique (tenant_id, user_id, question_id);

    alter table users 
       add constraint UK6dotkott2kjsp8vw4d0m25fb7 unique (email);

    alter table users 
       add constraint UK6km2m9i3vjuy36rnvkgj1l61s unique (uuid);

    alter table weekly_quiz_questions 
       add constraint UKox06n02po2lxniebluu9ffhwm unique (weekly_quiz_id, display_order);

    alter table weekly_quiz 
       add constraint UKp9tmnwyyjcjyys5cqkd8lbi6j unique (uuid);

    alter table written_answer_configs 
       add constraint UKsfq2asvehrrrrhgs9u54sue71 unique (question_id);

    alter table written_answer_configs 
       add constraint UK9163fbbmpfcknh9hrd7ouroft unique (uuid);

    alter table bookmark 
       add constraint FKcx0g6wx5875hvg34u9sdycfqw 
       foreign key (question_id) 
       references question (id);

    alter table bookmark 
       add constraint FK1enwi2h0ju8rtb6mteepblc4n 
       foreign key (tenant_id) 
       references tenants (id);

    alter table bookmark 
       add constraint FKo4vbqvq5trl11d85bqu5kl870 
       foreign key (user_id) 
       references users (id);

    alter table category 
       add constraint FKdck02abua98662khe1if6rn3u 
       foreign key (language_id) 
       references language (id);

    alter table category 
       add constraint FK2y94svpmqttx80mshyny85wqr 
       foreign key (parent_id) 
       references category (id);

    alter table daily_quiz_questions 
       add constraint FKd3ul6qo13cmac9dohixakh0ps 
       foreign key (daily_quiz_id) 
       references daily_quiz (id);

    alter table daily_quiz_questions 
       add constraint FKqulb4oilr6jh746xljoprp71p 
       foreign key (question_id) 
       references question (id);

    alter table daily_quiz 
       add constraint FK7ikg9flw48mbv5hng3v1cpun2 
       foreign key (tenant_id) 
       references tenants (id);

    alter table grading_criteria 
       add constraint FK4mqj909teqc3m0x2rw42yyxjg 
       foreign key (written_answer_config_id) 
       references written_answer_configs (id);

    alter table grading_criterion_keywords 
       add constraint FK9kbsbm04k9rf1gl6x9wwq9qrd 
       foreign key (grading_criterion_id) 
       references grading_criteria (id);

    alter table leaderboard_entry 
       add constraint FK4quk310k4lj4e8o97er1pn2gq 
       foreign key (category_id) 
       references category (id);

    alter table leaderboard_entry 
       add constraint FKkoh7rrbhjur65qytixbgdiw72 
       foreign key (tenant_id) 
       references tenants (id);

    alter table leaderboard_entry 
       add constraint FKohsdj6j36fnh5aof0tbuk5jby 
       foreign key (user_id) 
       references users (id);

    alter table leaderboard_entry 
       add constraint FKkx95uddw506qmlp94rtevhdd0 
       foreign key (weekly_quiz_id) 
       references weekly_quiz (id);

    alter table lesson 
       add constraint FK5fh9e98erf9mfa9udc11vlxtr 
       foreign key (category_id) 
       references category (id);

    alter table lesson 
       add constraint FK2i7a8pn3cueeqsh7dii3pkgrk 
       foreign key (tenant_id) 
       references tenants (id);

    alter table lesson_questions 
       add constraint FK8sm9cbqqul2em7q5qeyn1xso9 
       foreign key (lesson_id) 
       references lesson (id);

    alter table lesson_questions 
       add constraint FKk793906sw81xsm63hlsrn9hmv 
       foreign key (question_id) 
       references question (id);

    alter table question 
       add constraint FK7jaqbm9p4prg7n91dd1uabrvj 
       foreign key (category_id) 
       references category (id);

    alter table question_option 
       add constraint FKmmdv54rmm5hkgxbn1008ix87n 
       foreign key (question_id) 
       references question (id);

    alter table quiz_session 
       add constraint FK7tcq9e8j5piv3t904kl15vcwt 
       foreign key (category_id) 
       references category (id);

    alter table quiz_session 
       add constraint FKkty0h7kp5wq2bvcjvj4qyqhh6 
       foreign key (daily_quiz_id) 
       references daily_quiz (id);

    alter table quiz_session 
       add constraint FKl81yflkd376pcxxpl53f7oi8u 
       foreign key (tenant_id) 
       references tenants (id);

    alter table quiz_session 
       add constraint FK3vxr0hkfy3y0f00o21f9m5l5l 
       foreign key (user_id) 
       references users (id);

    alter table quiz_session 
       add constraint FK3c54maieyyxi3el9430iul2c3 
       foreign key (weekly_quiz_id) 
       references weekly_quiz (id);

    alter table refresh_tokens 
       add constraint FK1lih5y2npsf8u5o3vhdb9y0os 
       foreign key (user_id) 
       references users (id);

    alter table role_permissions 
       add constraint FKegdk29eiy7mdtefy5c7eirr6e 
       foreign key (permission_id) 
       references permissions (id);

    alter table role_permissions 
       add constraint FKn5fotdgk8d1xvo8nav9uv3muc 
       foreign key (role_id) 
       references roles (id);

    alter table roles 
       add constraint FKmvypqr2nolkxxru0qnbw8rh5m 
       foreign key (tenant_id) 
       references tenants (id);

    alter table staff 
       add constraint FK5aes4ihkx95t5h3fvhayg940u 
       foreign key (id) 
       references users (id);

    alter table students 
       add constraint FK7xqmtv7r2eb5axni3jm0a80su 
       foreign key (id) 
       references users (id);

    alter table tokens 
       add constraint FK2dylsfo39lgjyqml2tbe0b0ss 
       foreign key (user_id) 
       references users (id);

    alter table user_lesson_progress 
       add constraint FKpas5l5xusmnrilaqso4dvp9xc 
       foreign key (lesson_id) 
       references lesson (id);

    alter table user_lesson_progress 
       add constraint FK15tdn9l75kjm9imsarb223k9q 
       foreign key (user_id) 
       references users (id);

    alter table user_question_stats 
       add constraint FKedyrmo08s8o8985l3e3ymcb3d 
       foreign key (question_id) 
       references question (id);

    alter table user_question_stats 
       add constraint FKrm2abeptaqtr4ugqedmkfme5a 
       foreign key (tenant_id) 
       references tenants (id);

    alter table user_question_stats 
       add constraint FKl0cq16li4jeq5vhkr8lk70mdp 
       foreign key (user_id) 
       references users (id);

    alter table user_roles 
       add constraint FKh8ciramu9cc9q3qcqiv4ue8a6 
       foreign key (role_id) 
       references roles (id);

    alter table user_roles 
       add constraint FKhfh9dx7w3ubf1co1vdev94g3f 
       foreign key (user_id) 
       references users (id);

    alter table users 
       add constraint FK21hn1a5ja1tve7ae02fnn4cld 
       foreign key (tenant_id) 
       references tenants (id);

    alter table weekly_quiz_questions 
       add constraint FK25tun1cw356uokbsvu8g858q5 
       foreign key (question_id) 
       references question (id);

    alter table weekly_quiz_questions 
       add constraint FKkqqspw1ddyjv8j2xiot60l3hl 
       foreign key (weekly_quiz_id) 
       references weekly_quiz (id);

    alter table weekly_quiz 
       add constraint FKgjhhua4hyvx3npsgbp2ar8t4a 
       foreign key (tenant_id) 
       references tenants (id);

    alter table written_answer_configs 
       add constraint FKe323rcq3bh9up7a3hx09et6sh 
       foreign key (question_id) 
       references question (id);
