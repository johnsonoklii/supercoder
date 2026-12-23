create table project_git_connections (
 project_id varchar(36) primary key references projects(id),
 repository_id varchar(40) not null, full_name varchar(250) not null,
 encrypted_token varchar(4000), auto_create boolean not null,
 version bigint not null, updated_by varchar(36) not null references app_users(id),
 updated_at varchar(40) not null
);
create table issue_git_branches (
 issue_id varchar(36) primary key references issues(id),
 project_id varchar(36) not null references projects(id),
 repository_id varchar(40) not null, full_name varchar(250) not null,
 branch varchar(200) not null, base_branch varchar(100) not null, base_sha varchar(64),
 state varchar(24) not null check(state in ('PENDING','CREATING','READY','FAILED','NEEDS_CONFIRMATION')),
 error varchar(1000), creation_attempted boolean not null default false,
 attempt_id varchar(36), lease_until bigint not null default 0,
 created_by varchar(36) not null references app_users(id), updated_at varchar(40) not null,
 unique(repository_id,branch)
);
create index git_branches_pending on issue_git_branches(state,lease_until);
