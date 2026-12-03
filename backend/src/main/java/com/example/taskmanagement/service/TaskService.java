package com.example.taskmanagement.service;

import com.example.taskmanagement.auth.CurrentUserProvider;
import com.example.taskmanagement.dto.CreateTaskRequest;
import com.example.taskmanagement.dto.TaskResponse;
import com.example.taskmanagement.entity.Task;
import com.example.taskmanagement.entity.TaskCategory;
import com.example.taskmanagement.entity.User;
import com.example.taskmanagement.repository.TaskRepository;
import com.example.taskmanagement.repository.UserRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * タスクの「手続き」を行う層。登録と、1 件の取得。
 *
 * <p>入力の検証は、ここでは行わない。Controller が、検証係(TaskInputValidator)を通した後の
 * 入力(CreateTaskRequest)を、受け取る。
 */
@Service
public class TaskService {

    private final CurrentUserProvider currentUserProvider;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final EntityManager entityManager;

    public TaskService(
            CurrentUserProvider currentUserProvider,
            UserRepository userRepository,
            TaskRepository taskRepository,
            EntityManager entityManager) {
        this.currentUserProvider = currentUserProvider;
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.entityManager = entityManager;
    }

    /**
     * タスクを 1 件登録する。その分類の、列の末尾に追加する。
     *
     * <p>@Transactional: このメソッドの中の DB 操作を、「全部成功か、全部なかったことに」する 1 つのまとまりにする。
     * 途中で例外が起きると、ロールバックされ、何も保存されない(position の欠番も、できない)。
     *
     * @param input 検証係を通した入力(分類と期限日は、文字列。ここで、Java の型に変換する)
     * @return 保存したタスク(DB が付けた id・作成日時・更新日時を含む)
     */
    @Transactional
    public TaskResponse create(CreateTaskRequest input) {
        Long userId = currentUserProvider.currentUserId();

        // 0. 検証済みの文字列を、Java の型に変換する(検証済みなので、失敗しない)
        TaskCategory category = TaskCategory.fromValue(input.category())
                .orElseThrow(() -> new IllegalArgumentException("invalid category"));
        LocalDate dueDate = input.dueDate() == null ? null : LocalDate.parse(input.dueDate());

        // 1. 利用者の行をロックする。同じ利用者の同時の登録は、ここで順番待ちになる
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalStateException("current user not found"));

        // 2. その利用者・分類の、最大の position を調べ、+1 を、新しい position にする(なければ 1)
        int nextPosition = taskRepository.findMaxPosition(userId, category) + 1;

        // 3. 保存する(INSERT)。flush で、すぐ SQL を実行し、制約違反などを、この場で表に出す
        Task task = new Task(user, input.title(), input.memo(), dueDate, category, nextPosition);
        taskRepository.saveAndFlush(task);

        // 4. createdAt・updatedAt は、DB が付ける値。保存直後の Entity は空なので、DB から読み直す
        entityManager.refresh(task);

        return TaskResponse.from(task);
    }

    /**
     * タスクを 1 件取得する。他の利用者のタスクは、見つからない扱い。
     *
     * @throws TaskNotFoundException 見つからないとき
     */
    @Transactional(readOnly = true)
    public TaskResponse get(Long id) {
        Long userId = currentUserProvider.currentUserId();
        Task task = taskRepository.findByIdAndUserId(id, userId)
                .orElseThrow(TaskNotFoundException::new);
        return TaskResponse.from(task);
    }
}
