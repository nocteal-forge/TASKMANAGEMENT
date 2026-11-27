package com.example.taskmanagement;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.taskmanagement.service.TaskService;
import com.example.taskmanagement.validation.TaskInputValidator;
import com.example.taskmanagement.validation.ValidatedTask;
import com.example.taskmanagement.web.TaskController;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 「検証を通っていない入力が、保存される道」が、コード上、存在しないことの確認(構造のテスト)。
 * 将来、誰かが、道を作ってしまったら、このテストが失敗する。
 */
class NoValidationBypassTest {

    @Test
    @DisplayName("ValidatedTask は、final で、公開・継承用のコンストラクタを持たず、TaskInputValidator と同じパッケージにある")
    void validatedTaskCanOnlyBeCreatedByTheValidator() {
        assertTrue(Modifier.isFinal(ValidatedTask.class.getModifiers()));
        for (Constructor<?> constructor : ValidatedTask.class.getDeclaredConstructors()) {
            assertFalse(Modifier.isPublic(constructor.getModifiers()), "公開のコンストラクタがある");
            assertFalse(Modifier.isProtected(constructor.getModifiers()), "継承用のコンストラクタがある");
        }
        // 同じパッケージにあるのは、検証係(TaskInputValidator)
        assertEquals(TaskInputValidator.class.getPackageName(), ValidatedTask.class.getPackageName());
    }

    @Test
    @DisplayName("TaskService の公開メソッドは、create(ValidatedTask) と get(Long) だけ。登録の入口は、ValidatedTask を受け取るものだけ")
    void serviceOnlyAcceptsValidatedTasks() {
        Set<String> publicMethods = Arrays.stream(TaskService.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .map(method -> method.getName() + Arrays.stream(method.getParameterTypes())
                        .map(Class::getSimpleName).collect(Collectors.joining(",", "(", ")")))
                .collect(Collectors.toSet());
        assertEquals(Set.of("create(ValidatedTask)", "get(Long)"), publicMethods);
    }

    @Test
    @DisplayName("TaskController は、コンストラクタが 1 つ(引数は検証係と Service)で、Repository や EntityManager 型のフィールドを持たない")
    void controllerHasNoDirectDatabaseAccess() {
        Constructor<?>[] constructors = TaskController.class.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertArrayEquals(new Class<?>[] {TaskInputValidator.class, TaskService.class},
                constructors[0].getParameterTypes());
        for (var field : TaskController.class.getDeclaredFields()) {
            String type = field.getType().getName();
            assertFalse(type.contains("repository") || type.contains("EntityManager"), "DB への直接の道: " + type);
        }
    }

    @Test
    @DisplayName("TaskController で、POST を処理するメソッドは、1 つだけ(呼び出しの順序は、このテストの対象外)")
    void controllerHasSingleCreateEntryPoint() {
        long postHandlers = Arrays.stream(TaskController.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(
                        org.springframework.web.bind.annotation.PostMapping.class))
                .map(Method::getName)
                .count();
        assertEquals(1, postHandlers);
    }
}
