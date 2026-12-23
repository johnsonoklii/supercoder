package top.supercoder.scplatform;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class TaskMembershipMigrationTests {
  @Test
  void existingCreatorsAssigneesAndMessageAuthorsBecomeFamilyMembers() {
    String url = "jdbc:h2:mem:migration-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
    Flyway.configure().dataSource(url, "sa", "").target("1").load().migrate();
    JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(url, "sa", ""));
    for (String user :
        List.of("creator", "assignee", "childCreator", "author", "unrelated", "former")) {
      jdbc.update(
          "insert into app_users values(?,?,?,?,?)",
          user,
          user + "@example.com",
          user,
          "unused",
          "2026-01-01T00:00:00Z");
    }
    jdbc.update(
        "insert into workspaces values('workspace','Team','creator','2026-01-01T00:00:00Z')");
    jdbc.update(
        "insert into projects"
            + " values('project','workspace','App','APP','','','main',2,false,'2026-01-01T00:00:00Z')");
    for (String user : List.of("creator", "assignee", "childCreator", "author", "unrelated"))
      jdbc.update("insert into project_members values('project',?,'MEMBER')", user);
    jdbc.update(
        "insert into"
            + " issues(id,project_id,number,parent_id,title,description,acceptance,status,assignee_id,branch,created_by,created_at,updated_at)"
            + " values('root','project',1,null,'Root','','','READY','assignee','','creator','2026-01-01T00:00:00Z','2026-01-01T00:00:00Z')");
    jdbc.update(
        "insert into"
            + " issues(id,project_id,number,parent_id,title,description,acceptance,status,assignee_id,branch,created_by,created_at,updated_at)"
            + " values('child','project',2,'root','Child','','','READY','assignee','','childCreator','2026-01-01T00:00:00Z','2026-01-01T00:00:00Z')");
    for (String user : List.of("author", "former", "creator"))
      jdbc.update(
          "insert into task_messages(issue_id,author_id,client_message_id,body,created_at)"
              + " values('child',?,?,'History','2026-01-01T00:00:00Z')",
          user,
          UUID.randomUUID().toString());

    Flyway.configure().dataSource(url, "sa", "").load().migrate();
    assertThat(
            jdbc.queryForList(
                "select user_id from issue_members where root_issue_id='root'", String.class))
        .containsExactlyInAnyOrder("creator", "assignee", "childCreator", "author");
    assertThat(
            jdbc.queryForObject(
                "select count(*) from issue_members where root_issue_id='child'", Long.class))
        .isZero();
    assertThat(jdbc.queryForObject("select count(*) from task_messages", Long.class)).isEqualTo(3);
  }
}
