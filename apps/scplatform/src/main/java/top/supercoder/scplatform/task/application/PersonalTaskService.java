package top.supercoder.scplatform.task.application;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.supercoder.scplatform.collaboration.application.AccessService;
import top.supercoder.scplatform.shared.domain.BusinessException;
import top.supercoder.scplatform.shared.domain.Fields;
import top.supercoder.scplatform.task.domain.PersonalTask;
import top.supercoder.scplatform.task.domain.TaskRepository;

@Service
@Transactional(readOnly = true)
public class PersonalTaskService {
  private final TaskRepository tasks;
  private final AccessService access;

  public PersonalTaskService(TaskRepository tasks, AccessService access) {
    this.tasks = tasks;
    this.access = access;
  }

  public record Page(List<PersonalTask> items, boolean hasMore) {}

  public Page list(String userId, String workspaceId, PersonalTask.Query query) {
    access.workspace(workspaceId, userId);
    if (query.offset() < 0 || query.offset() > 1_000_000) throw BusinessException.invalid("分页位置无效");
    String search = query.search().trim();
    if (search.length() > 200) throw BusinessException.invalid("搜索内容不能超过 200 字");
    String projectId = Fields.optionalId(query.projectId());
    if (projectId != null && !access.project(projectId, userId).workspaceId().equals(workspaceId))
      throw BusinessException.forbidden();
    var selected =
        new PersonalTask.Query(query.view(), query.filter(), projectId, search, query.offset());
    List<PersonalTask> rows = tasks.personalList(workspaceId, userId, selected);
    return new Page(rows.stream().limit(50).toList(), rows.size() > 50);
  }
}
