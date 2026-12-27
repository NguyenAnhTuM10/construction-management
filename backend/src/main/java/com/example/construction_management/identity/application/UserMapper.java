package com.example.construction_management.identity.application;


import com.example.construction_management.identity.application.dto.UserResponse;
import com.example.construction_management.identity.domain.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface UserMapper {

    @Mapping(source = "role.name", target = "role")
    @Mapping(source = "employee.id", target = "employeeId")
    @Mapping(source = "employee.name", target = "employeeName")
    @Mapping(source = "employee.department.name", target = "departmentName")
    UserResponse toUserResponse(User user);

    List<UserResponse> toUserResponseList(List<User> user);



}