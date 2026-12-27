package com.example.construction_management.identity.application;

import com.example.construction_management.entity.Employee;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.identity.application.dto.RegisterRequest;
import com.example.construction_management.identity.application.dto.RegisterResponse;
import com.example.construction_management.identity.application.dto.UpdateUserRoleRequest;
import com.example.construction_management.identity.application.dto.UserResponse;
import com.example.construction_management.identity.domain.Role;
import com.example.construction_management.identity.domain.RoleRepository;
import com.example.construction_management.identity.domain.User;
import com.example.construction_management.identity.domain.UserRepository;
import com.example.construction_management.repository.EmployeeRepository;
import com.example.construction_management.shared.security.RoleName;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

/** Việc ADMIN làm với tài khoản: tạo, đổi vai trò, khóa, đặt lại mật khẩu, xóa. */
@Service
@RequiredArgsConstructor
public class UserAccountService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final EmployeeRepository employeeRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenStore refreshTokens;

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new BusinessException(ErrorCode.USER_EXISTED);
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        Employee employee = unlinkedEmployee(request.getEmployeeId());
        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(findRole(request.getRoleName()))
                .employee(employee)
                .locked(false)
                .build();
        if (employee != null) {
            employee.setUser(user);
        }
        User saved = userRepository.save(user);
        return RegisterResponse.builder()
                .id(saved.getId())
                .username(saved.getUsername())
                .email(saved.getEmail())
                .build();
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getUsers() {
        return userMapper.toUserResponseList(userRepository.findAll());
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        return userMapper.toUserResponse(findUser(id));
    }

    @Transactional
    public UserResponse updateUserRole(UpdateUserRoleRequest request) {
        serializeAdminChanges();
        User user = findUser(request.getUserId());
        Role role = findRole(request.getRoleName());
        if (isLastUsableAdmin(user) && !RoleName.ADMIN.name().equals(role.getName())) {
            throw new BusinessException(ErrorCode.LAST_ADMIN);
        }
        user.setRole(role);
        return userMapper.toUserResponse(user);
    }

    /** Gắn hoặc gỡ (employeeId null) nhân viên của một tài khoản. */
    @Transactional
    public UserResponse linkEmployee(Long userId, Long employeeId) {
        User user = findUser(userId);
        Employee current = user.getEmployee();
        if (current != null && current.getId().equals(employeeId)) {
            return userMapper.toUserResponse(user);
        }
        Employee employee = unlinkedEmployee(employeeId);
        if (current != null) {
            current.setUser(null);
        }
        user.setEmployee(employee);
        if (employee != null) {
            employee.setUser(user);
        }
        return userMapper.toUserResponse(user);
    }

    @Transactional
    public void deleteUser(Long id) {
        serializeAdminChanges();
        User user = findUser(id);
        if (user.hasRole(RoleName.ADMIN.name())) {
            throw new BusinessException(ErrorCode.CANNOT_DELETE_ADMIN);
        }
        if (user.getEmployee() != null) {
            // Gỡ chiều ngược, nếu không Hibernate thấy nhân viên còn trỏ tới một đối tượng đã xóa
            user.getEmployee().setUser(null);
        }
        try {
            userRepository.delete(user);
            userRepository.flush();
        } catch (DataIntegrityViolationException e) {
            // Phiếu kho, thanh toán, lương, công việc còn trỏ tới người này
            throw new BusinessException(ErrorCode.ACCOUNT_IN_USE);
        }
    }

    @Transactional
    public void resetPassword(Long userId, String newPassword) {
        User user = findUser(userId);
        user.setPassword(passwordEncoder.encode(newPassword));
        refreshTokens.revokeAllOf(user);
    }

    @Transactional
    public UserResponse toggleLock(Long userId, boolean locked) {
        serializeAdminChanges();
        User user = findUser(userId);
        if (locked && user.hasRole(RoleName.ADMIN.name())) {
            throw new BusinessException(ErrorCode.CANNOT_LOCK_ADMIN);
        }
        user.setLocked(locked);
        if (locked) {
            refreshTokens.revokeAllOf(user);
        }
        return userMapper.toUserResponse(user);
    }

    /**
     * Khóa dòng vai trò ADMIN để các thay đổi có thể làm mất ADMIN cuối cùng chạy lần lượt.
     * Phải là câu lệnh đầu tiên của transaction, để những lần đọc sau thấy kết quả của transaction trước.
     */
    private void serializeAdminChanges() {
        roleRepository.lockByName(RoleName.ADMIN.name());
    }

    private boolean isLastUsableAdmin(User user) {
        return user.hasRole(RoleName.ADMIN.name())
                && !user.isLockedOut()
                && userRepository.countUnlockedByRoleName(RoleName.ADMIN.name()) <= 1;
    }

    private Employee unlinkedEmployee(Long employeeId) {
        if (employeeId == null) {
            return null;
        }
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EMPLOYEE_NOT_FOUND));
        if (userRepository.findByEmployeeId(employeeId).isPresent()) {
            throw new BusinessException(ErrorCode.EMPLOYEE_ALREADY_HAS_ACCOUNT);
        }
        return employee;
    }

    /** Tên vai trò không phân biệt hoa thường; bỏ trống là USER. Chỉ nhận năm vai trò của hệ thống. */
    private Role findRole(String requested) {
        String name = requested == null || requested.isBlank() ? RoleName.USER.name() : requested.strip();
        return Arrays.stream(RoleName.values())
                .filter(role -> role.name().equalsIgnoreCase(name))
                .findFirst()
                .flatMap(role -> roleRepository.findByName(role.name()))
                .orElseThrow(() -> new BusinessException(ErrorCode.ROLE_NOT_FOUND));
    }

    private User findUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }
}
