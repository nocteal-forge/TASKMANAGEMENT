package com.example.taskmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.taskmanagement.auth.CurrentUserProvider;
import com.example.taskmanagement.dto.CreateTaskRequest;
import com.example.taskmanagement.dto.TaskResponse;
import com.example.taskmanagement.entity.Task;
import com.example.taskmanagement.entity.TaskCategory;
import com.example.taskmanagement.entity.User;
import com.example.taskmanagement.repository.TaskRepository;
import com.example.taskmanagement.repository.UserRepository;
import com.example.taskmanagement.validation.TaskInputValidator;
import com.example.taskmanagement.validation.ValidatedTask;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * TaskService の単体テスト。Repository・EntityManager・CurrentUserProvider は、偽物(モック)。DB は使わない。
 * 「どの順番で、何を呼ぶか」を確かめる(実際の DB での動作は、工程 3-B と工程 5 で確認する)。
 */
@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    private static final Long USER_ID = 7L;

    @Mock
    private CurrentUserProvider currentUserProvider;
    @Mock
    private UserRepository userRepository;
    @Mock
    private TaskRepository taskRepository;
    @Mock
    private EntityManager entityManager;

    private TaskService service;
    private final User user = new User("dev-local-user", "!locked");

    @BeforeEach
    void setUp() {
        service = new TaskService(currentUserProvider, userRepository, taskRepository, entityManager);
    }

    /** ValidatedTask は、検証係を通してしか作れない。テストでも、本物の検証係を使う。 */
    private ValidatedTask validated(String title, String category, String memo, String dueDate) {
        return new TaskInputValidator().validateForCreate(new CreateTaskRequest(title, category, memo, dueDate));
    }

    @Test
    @DisplayName("登録: 利用者の行をロック → 最大 position を取得 → 保存 → 読み直し の順。position は最大 + 1")
    void createFollowsTheExpectedOrder() {
        when(currentUserProvider.currentUserId()).thenReturn(USER_ID);
        when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(user));
        when(taskRepository.findMaxPosition(USER_ID, TaskCategory.TODAY)).thenReturn(2);
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskResponse response = service.create(validated(" 請求書 ", "today", "メモ", "2026-12-01"));

        InOrder order = inOrder(userRepository, taskRepository, entityManager);
        order.verify(userRepository).findByIdForUpdate(USER_ID);
        order.verify(taskRepository).findMaxPosition(USER_ID, TaskCategory.TODAY);
        order.verify(taskRepository).saveAndFlush(any(Task.class));
        order.verify(entityManager).refresh(any(Task.class));

        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).saveAndFlush(captor.capture());
        Task saved = captor.getValue();
        assertSame(user, saved.getUser());
        assertEquals("請求書", saved.getTitle()); // 検証係が整えた値
        assertEquals("メモ", saved.getMemo());
        assertEquals(LocalDate.of(2026, 12, 1), saved.getDueDate());
        assertEquals(TaskCategory.TODAY, saved.getCategory());
        assertEquals(3, saved.getPosition()); // 最大 2 の次
        assertEquals(3, response.position());
        assertEquals("today", response.category());
    }

    @Test
    @DisplayName("登録: 空の分類(最大 0)は position 1。完了列も同じ(末尾)")
    void createInEmptyCategoryGetsPositionOne() {
        when(currentUserProvider.currentUserId()).thenReturn(USER_ID);
        when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.of(user));
        when(taskRepository.findMaxPosition(USER_ID, TaskCategory.COMPLETED)).thenReturn(0);
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskResponse response = service.create(validated("完了済みの作業", "completed", null, null));

        assertEquals(1, response.position());
        assertEquals("completed", response.category());
    }

    @Test
    @DisplayName("登録: 利用者が見つからなければ例外。何も保存しない")
    void createFailsWhenUserIsMissing() {
        when(currentUserProvider.currentUserId()).thenReturn(USER_ID);
        when(userRepository.findByIdForUpdate(USER_ID)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> service.create(validated("x", "today", null, null)));
        verify(taskRepository, never()).saveAndFlush(any(Task.class));
    }

    @Test
    @DisplayName("詳細: 現在の利用者の id と、タスクの id の両方で探す")
    void getUsesCurrentUser() {
        when(currentUserProvider.currentUserId()).thenReturn(USER_ID);
        Task task = new Task(user, "歯医者", null, null, TaskCategory.TOMORROW, 4);
        when(taskRepository.findByIdAndUserId(5L, USER_ID)).thenReturn(Optional.of(task));

        TaskResponse response = service.get(5L);

        assertEquals("歯医者", response.title());
        assertEquals("tomorrow", response.category());
        assertEquals(4, response.position());
    }

    @Test
    @DisplayName("詳細: 見つからなければ TaskNotFoundException(他の利用者のタスクも、同じ)")
    void getNotFound() {
        when(currentUserProvider.currentUserId()).thenReturn(USER_ID);
        when(taskRepository.findByIdAndUserId(5L, USER_ID)).thenReturn(Optional.empty());

        assertThrows(TaskNotFoundException.class, () -> service.get(5L));
    }
}
