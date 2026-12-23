alter table coordination_notices add column kind varchar(24) not null default 'ACTIVITY'
 check(kind in ('ACTIVITY','INVITATION','BASELINE','DELIVERY','CHANGES_REQUESTED'));
alter table coordination_notices add column link_id varchar(36) references coordination_links(id);
