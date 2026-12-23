create index issues_assignee_view on issues(assignee_id, archived, updated_at, id);
create index issue_members_user_root on issue_members(user_id, root_issue_id);
