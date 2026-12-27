package com.example.construction_management.security;

import com.example.construction_management.shared.security.AllowedRoles;
import com.example.construction_management.shared.security.AnyAuthenticated;
import com.example.construction_management.shared.security.PublicEndpoint;
import com.example.construction_management.support.Account;
import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.DatabaseSnapshot;
import com.example.construction_management.support.Dataset;
import com.example.construction_management.support.PermissionTable;
import com.example.construction_management.support.PermissionTable.Rule;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** AC D1, D2, AC-1.2: mọi API × (năm vai trò + chưa đăng nhập) khớp bảng quyền. */
class PermissionSweepTest extends ApiTest {

    private static final String ANONYMOUS = "CHƯA ĐĂNG NHẬP";
    private static final String MISSING_ID = "999999";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void theApplicationExposesExactlyTheApisInTheTable() {
        List<String> inTable = PermissionTable.rules().stream().map(Rule::api).toList();
        List<String> inApplication = List.copyOf(applicationApis().keySet());

        assertThat(inApplication).as("danh sách API quét được").isNotEmpty();
        assertThat(inTable).doesNotHaveDuplicates();
        assertThat(inApplication).as("API của ứng dụng so với permissions.csv")
                .containsExactlyInAnyOrderElementsOf(inTable);
    }

    @Test
    void everyApiDeclaresWhoMayCallIt() {
        Map<String, HandlerMethod> apis = applicationApis();
        assertThat(apis).isNotEmpty();

        assertThat(apis.entrySet().stream()
                .filter(api -> !declaresAccess(api.getValue()))
                .map(Map.Entry::getKey))
                .as("API chưa khai báo quyền")
                .isEmpty();
    }

    @Test
    void deniedCallersGet401Or403AndChangeNothing() {
        Map<String, String> tokens = tokensPerActor();
        Map<String, Long> before = DatabaseSnapshot.checksums(jdbc);
        List<String> wrong = new ArrayList<>();

        for (Rule rule : PermissionTable.rules()) {
            if (rule.isPublic()) {
                continue;
            }
            tokens.forEach((actor, token) -> {
                if (rule.roles().contains(actor)) {
                    return;
                }
                int expected = actor.equals(ANONYMOUS) ? 401 : 403;
                Reply reply = callWithMissingIds(rule, token);
                if (reply.status() != expected || !isErrorBody(reply, expected)) {
                    wrong.add(rule.api() + " / " + actor + ": mong " + expected + " kèm thân ApiResponse, nhận " + reply);
                }
            });
        }

        assertThat(wrong).as("ô đáng lẽ bị từ chối").isEmpty();
        assertThat(DatabaseSnapshot.checksums(jdbc)).isEqualTo(before);
    }

    @Test
    void allowedCallersAreNeverRejectedAsUnauthenticatedOrForbidden() {
        Map<String, String> tokens = tokensPerActor();
        List<String> wrong = new ArrayList<>();

        for (Rule rule : PermissionTable.rules()) {
            tokens.forEach((actor, token) -> {
                if (!rule.isPublic() && !rule.roles().contains(actor)) {
                    return;
                }
                Reply reply = rule.isPublic() ? callPublic(rule, token) : callWithMissingIds(rule, token);
                if (reply.status() == 401 || reply.status() == 403) {
                    wrong.add(rule.api() + " / " + actor + ": " + reply);
                }
            });
        }

        assertThat(wrong).as("ô đáng lẽ được phép").isEmpty();
    }

    @Test
    void everyReadSucceedsWithRealDataForEveryAllowedRole() {
        Dataset set = Dataset.create(data);
        List<String> wrong = new ArrayList<>();

        for (String role : PermissionTable.ROLES) {
            Account actor = data.account(role);
            long task = data.task(actor.employeeId(), set.owner().id());
            String token = api.token(actor);
            PermissionTable.rules().stream()
                    .filter(rule -> rule.method().equals("GET") && rule.roles().contains(role))
                    .forEach(rule -> {
                        Reply reply = api.get(set.url(rule.path(), task, actor.id()), token);
                        if (!reply.is2xx()) {
                            wrong.add(rule.api() + " / " + role + ": " + reply);
                        }
                    });
        }

        assertThat(wrong).as("GET với dữ liệu thật").isEmpty();
    }

    private Map<String, HandlerMethod> applicationApis() {
        Map<String, HandlerMethod> apis = new TreeMap<>();
        handlerMapping.getHandlerMethods().forEach((mapping, handler) -> {
            if (!handler.getBeanType().getPackageName().startsWith("com.example.construction_management")
                    || handler.getBeanType() == UndeclaredEndpointController.class) {
                return;
            }
            assertThat(mapping.getPathPatternsCondition()).isNotNull();
            List<String> methods = mapping.getMethodsCondition().getMethods().isEmpty()
                    ? List.of("ANY")
                    : mapping.getMethodsCondition().getMethods().stream().map(Enum::name).toList();
            mapping.getPathPatternsCondition().getPatternValues().forEach(path ->
                    methods.forEach(method -> apis.put(method + " " + path, handler)));
        });
        return apis;
    }

    private static boolean declaresAccess(HandlerMethod handler) {
        return Stream.of(AllowedRoles.class, AnyAuthenticated.class, PublicEndpoint.class)
                .anyMatch((Class<? extends Annotation> annotation) ->
                        AnnotatedElementUtils.hasAnnotation(handler.getMethod(), annotation)
                                || AnnotatedElementUtils.hasAnnotation(handler.getBeanType(), annotation));
    }

    private Map<String, String> tokensPerActor() {
        Map<String, String> tokens = new LinkedHashMap<>();
        PermissionTable.ROLES.forEach(role -> tokens.put(role, tokenFor(role)));
        tokens.put(ANONYMOUS, null);
        return tokens;
    }

    /** Id không tồn tại và body rỗng, để lệnh ghi được phép cũng không phá dữ liệu. */
    private Reply callWithMissingIds(Rule rule, String token) {
        String path = rule.path().replaceAll("\\{[^}]+}", MISSING_ID);
        Object body = rule.method().equals("GET") || rule.method().equals("DELETE") ? null : "{}";
        return api.call(HttpMethod.valueOf(rule.method()), path, token, body);
    }

    /** API công khai cần dữ liệu đúng, nếu không 401 là do dữ liệu chứ không phải do quyền. */
    private Reply callPublic(Rule rule, String token) {
        Account account = data.account("USER");
        Object body = switch (rule.path()) {
            case "/auth/login" -> Map.of("username", account.username(), "password", account.password());
            case "/auth/refresh", "/auth/logout" ->
                    Map.of("refreshToken", api.login(account.username(), account.password()).refresh());
            default -> throw new AssertionError("API công khai ngoài dự kiến: " + rule.api());
        };
        return api.call(HttpMethod.valueOf(rule.method()), rule.path(), token, body);
    }

    private static boolean isErrorBody(Reply reply, int status) {
        if (!reply.body().startsWith("{")) {
            return false;
        }
        var json = reply.json();
        return json.has("success") && !json.get("success").asBoolean() && json.has("code")
                && json.has("message") && json.path("statusCode").asInt() == status;
    }
}
