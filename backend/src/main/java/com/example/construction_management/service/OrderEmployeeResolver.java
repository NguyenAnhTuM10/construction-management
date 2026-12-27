package com.example.construction_management.service;

import com.example.construction_management.entity.Employee;
import com.example.construction_management.exception.BusinessException;
import com.example.construction_management.exception.ErrorCode;
import com.example.construction_management.identity.application.CurrentAccountService;
import com.example.construction_management.repository.EmployeeRepository;
import com.example.construction_management.shared.security.CurrentUser;
import com.example.construction_management.shared.security.RoleName;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Nhân viên ghi trên đơn. Chỉ ADMIN được ghi đơn cho người khác, để không ai đổi được doanh số của nhau. */
@Component
@RequiredArgsConstructor
public class OrderEmployeeResolver {

    private final CurrentUser currentUser;
    private final CurrentAccountService currentAccount;
    private final EmployeeRepository employeeRepository;

    public Employee forNewOrder(Long requestedId) {
        return chosenByCaller(requestedId).orElseGet(this::own);
    }

    /** Rỗng nghĩa là giữ nguyên nhân viên của đơn. */
    public Optional<Employee> chosenByCaller(Long requestedId) {
        if (requestedId == null || !currentUser.hasAnyRole(RoleName.ADMIN)) {
            return Optional.empty();
        }
        return Optional.of(employeeRepository.findById(requestedId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EMPLOYEE_NOT_FOUND)));
    }

    private Employee own() {
        Employee employee = currentAccount.require().getEmployee();
        if (employee == null) {
            throw new BusinessException(ErrorCode.ACCOUNT_HAS_NO_EMPLOYEE);
        }
        return employee;
    }
}
