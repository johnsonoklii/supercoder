package top.supercoder.scplatform.activity.domain;

import java.util.*;
import top.supercoder.scplatform.activity.domain.Activity.Change;

public final class Changes {
  private final List<Change> values = new ArrayList<>();

  public Changes field(String field, Object before, Object after) {
    if (!Objects.equals(before, after))
      values.add(
          new Change(
              field,
              before == null ? null : before.toString(),
              after == null ? null : after.toString()));
    return this;
  }

  public List<Change> values() {
    return List.copyOf(values);
  }
}
