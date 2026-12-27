package com.example.construction_management.security;

import com.example.construction_management.support.ApiTest;
import com.example.construction_management.support.PermissionTable;
import com.example.construction_management.support.Reply;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** AC D2: API không khai báo quyền thì bị từ chối, kể cả với ADMIN. */
class DefaultDenyTest extends ApiTest {

    @Test
    void anUndeclaredEndpointIsForbiddenForEveryRoleIncludingAdmin() {
        for (String role : PermissionTable.ROLES) {
            String token = tokenFor(role);
            for (HttpMethod method : List.of(HttpMethod.GET, HttpMethod.POST)) {
                Reply reply = api.call(method, UndeclaredEndpointController.PATH, token, null);

                assertThat(reply.status()).as("%s %s", role, method).isEqualTo(403);
                assertThat(reply.body()).doesNotContain(UndeclaredEndpointController.SECRET);
            }
        }
    }

    @Test
    void anUndeclaredEndpointIsUnauthorizedWithoutLogin() {
        Reply reply = api.get(UndeclaredEndpointController.PATH, null);

        assertThat(reply.status()).isEqualTo(401);
        assertThat(reply.body()).doesNotContain(UndeclaredEndpointController.SECRET);
    }
}
