package com.app.ecom.service;

import com.app.ecom.repository.UserRepository;
import com.app.ecom.entity.User;
import com.app.ecom.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;


    public List<User> getAllUsers(){
        return userRepository.findAll();
    }

    public User addUser( User user){
        return userRepository.save(user);
    }

    public User getUserById(Long id){
        return userRepository.findById(id)
                .orElseThrow(()->
                        new ResourceNotFoundException("User not found with id: " + id)
                );
    }

    public void deleteUserById(Long id) {
        if(!userRepository.existsById(id)){
            throw(new ResourceNotFoundException("User not found with id: " + id));
        }
        userRepository.deleteById(id);
    }

}
