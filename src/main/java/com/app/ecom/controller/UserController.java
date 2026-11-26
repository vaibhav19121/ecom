package com.app.ecom.controller;

import com.app.ecom.common.response.ApiResponse;
import com.app.ecom.entity.User;
import com.app.ecom.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;


    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<User>>> getAllUsers(){
        List<User> users = userService.getAllUsers();
        return ResponseEntity.ok(ApiResponse.success("users fetched successfully",users));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<User>> addUser(@RequestBody User user){
        User userData=userService.addUser(user);
        return ResponseEntity.ok(ApiResponse.success("user added successfully",userData));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<User>> getUserByID(@PathVariable Long id){
        User user =  userService.getUserById(id);
        return ResponseEntity.ok(ApiResponse.success("user fetched successfully",user));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteUserById(@PathVariable Long id){
        userService.deleteUserById(id);
        return ResponseEntity.ok(
                ApiResponse.success("Product deleted successfully", null)
        );
    }


}
