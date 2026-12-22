package com.rahul.jodaan.service;

import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.repository.DatabaseManager;
import com.rahul.jodaan.repository.UserRepository;

/**
 * Handles demo authentication and current session state.
 */
public class AuthService {

    private final UserRepository userRepository = new UserRepository();
    private User currentUser;
    private StudentProfile currentProfile;

    public User loginDemoStudent() {
        User user = userRepository.findByEmail("rahul@gecjamui.ac.in");
        if (user == null) {
            user = userRepository.findFirstByRole("STUDENT");
        }
        setSession(user);
        return currentUser;
    }

    public User loginDemoAdmin() {
        User user = userRepository.findFirstByRole("ADMIN");
        setSession(user);
        return currentUser;
    }

    public User loginByEmail(String email) {
        User user = userRepository.findByEmail(email);
        if (user != null) {
            setSession(user);
        }
        return user;
    }

    public void refreshProfile() {
        if (currentUser != null) {
            currentProfile = userRepository.findProfileByUserId(currentUser.getId());
        }
    }

    private void setSession(User user) {
        this.currentUser = user;
        if (user != null) {
            this.currentProfile = userRepository.findProfileByUserId(user.getId());
        } else {
            this.currentProfile = null;
        }
    }

    public void setSessionUser(User user) {
        setSession(user);
    }

    public User loginAsGuest() {
        User guest = new User(0, "Guest Visitor", "guest@jodaan.local", "", "GUEST", 1);
        guest.setVerificationStatus("GUEST");
        guest.setActive(true);
        guest.setCollegeName("BEU Public Preview");
        this.currentUser = guest;
        this.currentProfile = null;
        return guest;
    }

    public void logout() {
        this.currentUser = null;
        this.currentProfile = null;
    }

    public void resetDemoData() {
        String email = currentUser != null ? currentUser.getEmail() : "rahul@gecjamui.ac.in";
        DatabaseManager.resetDemoData();
        User reloaded = userRepository.findByEmail(email);
        if (reloaded == null) {
            reloaded = userRepository.findFirstByRole("STUDENT");
        }
        setSession(reloaded);
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public StudentProfile getCurrentProfile() {
        return currentProfile;
    }

    public boolean isAdmin() {
        return currentUser != null && "ADMIN".equalsIgnoreCase(currentUser.getRole());
    }
}
