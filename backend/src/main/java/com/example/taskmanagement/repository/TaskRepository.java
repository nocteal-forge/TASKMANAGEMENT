package com.example.taskmanagement.repository;

import com.example.taskmanagement.entity.Task;
import com.example.taskmanagement.entity.TaskCategory;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** tasks テーブルの Repository(Spring Data JPA)。DB に対する処理を、メソッドごとに定義する。 */
public interface TaskRepository extends JpaRepository<Task, Long> {

    /**
     * 指定した利用者・分類の、最大の position を返す(SELECT max(position) ...)。
     * タスクが 1 件もなければ 0(coalesce は、null のときに、代わりの値を使う関数)。
     * 新しいタスクの position は、この値 + 1 にする(列の末尾に追加)。
     */
    @Query("select coalesce(max(t.position), 0) from Task t where t.user.id = :userId and t.category = :category")
    int findMaxPosition(@Param("userId") Long userId, @Param("category") TaskCategory category);

    /**
     * id と利用者の両方が一致するタスクを 1 件探す(SELECT ... WHERE id = ? AND user_id = ?)。
     * 他の利用者のタスクは、id が合っていても、見つからない(存在を知らせないため)。
     */
    @Query("select t from Task t where t.id = :id and t.user.id = :userId")
    Optional<Task> findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);
}
