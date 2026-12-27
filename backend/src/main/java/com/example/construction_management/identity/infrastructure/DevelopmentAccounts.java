package com.example.construction_management.identity.infrastructure;

import com.example.construction_management.entity.Department;
import com.example.construction_management.entity.Employee;
import com.example.construction_management.identity.domain.RoleRepository;
import com.example.construction_management.identity.domain.User;
import com.example.construction_management.identity.domain.UserRepository;
import com.example.construction_management.repository.DepartmentRepository;
import com.example.construction_management.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tạo tài khoản mẫu còn thiếu ở dev. Tài khoản đã có thì giữ nguyên, kể cả mật khẩu đã đổi;
 * chỉ bổ sung nhân viên mẫu nếu chưa gắn, vì không có nhân viên thì không tạo được đơn.
 */
@Slf4j
@Component
@Profile("dev")
@Order(1)
@RequiredArgsConstructor
public class DevelopmentAccounts implements ApplicationRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (DefaultAccount account : DefaultAccount.values()) {
            User user = userRepository.findByUsername(account.username).orElseGet(() -> create(account));
            if (account.employeeName != null && user.getEmployee() == null) {
                linkSampleEmployee(user, account.employeeName);
            }
        }
    }

    private User create(DefaultAccount account) {
        User user = userRepository.save(User.builder()
                .username(account.username)
                .password(passwordEncoder.encode(account.password))
                .email(account.username + "@localhost")
                .role(roleRepository.findByName(account.role.name()).orElseThrow())
                .locked(false)
                .build());
        log.info("Đã tạo tài khoản mẫu {}", account.username);
        return user;
    }

    private void linkSampleEmployee(User user, String name) {
        // Báo cáo doanh thu theo nhân viên bỏ qua người không có phòng ban
        Department department = departmentRepository.findAll().stream().findFirst().orElse(null);
        Employee employee = employeeRepository.findByNameContainingIgnoreCase(name).stream()
                .filter(sample -> sample.getUser() == null)
                .findFirst()
                .orElseGet(() -> employeeRepository.save(Employee.builder().name(name).department(department).build()));
        employee.setUser(user);
        user.setEmployee(employee);
        log.info("Đã gắn nhân viên mẫu cho tài khoản {}", user.getUsername());
    }
}
