package com.example.taskmanagement.service;

import com.example.taskmanagement.auth.CurrentUserProvider;
import com.example.taskmanagement.dto.TaskResponse;
import com.example.taskmanagement.entity.Task;
import com.example.taskmanagement.entity.User;
import com.example.taskmanagement.repository.TaskRepository;
import com.example.taskmanagement.repository.UserRepository;
import com.example.taskmanagement.validation.ValidatedTask;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * タスクの「手続き」を行う層。登録と、1 件の取得。
 *
 * <p>入力の検証は、ここでは行わない。登録の入口(create)は、検証済みの型である ValidatedTask だけを受け取る。
 * ValidatedTask は、コンストラクタが package-private で、別パッケージからの直接の生成を制限している。
 * ただし、Repository など、他の経路で、検証を通さずに保存される可能性まで、排除するものではない。
 * この Service の公開メソッドの一覧は、NoValidationBypassTest で確認している。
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
     * @param input 検証済みの入力
     * @return 保存したタスク(DB が付けた id・作成日時・更新日時を含む)
     */
    @Transactional
    public TaskResponse create(ValidatedTask input) {
        Long userId = currentUserProvider.currentUserId();

        // 1. 利用者の行をロックする。同じ利用者の同時の登録は、ここで順番待ちになる
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalStateException("current user not found"));

        // 2. その利用者・分類の、最大の position を調べ、+1 を、新しい position にする(なければ 1)
        int nextPosition = taskRepository.findMaxPosition(userId, input.category()) + 1;

        // 3. 保存する(INSERT)。flush で、すぐ SQL を実行し、制約違反などを、この場で表に出す
        Task task = new Task(user, input.title(), input.memo(), input.dueDate(), input.category(), nextPosition);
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
