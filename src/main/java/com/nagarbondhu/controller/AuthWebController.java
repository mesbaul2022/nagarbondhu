package com.nagarbondhu.controller;

import com.nagarbondhu.dto.request.RegisterRequest;
import com.nagarbondhu.dto.request.UpdateProfileRequest;
import com.nagarbondhu.dto.response.UserResponse;
import com.nagarbondhu.service.AuthService;
import com.nagarbondhu.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@Slf4j
public class AuthWebController {

    private final AuthService authService;
    private final UserService userService;

    @GetMapping("/")
    public String index(Model model, Authentication authentication) {
        if (isAuthenticatedUser(authentication)) {
            model.addAttribute("authenticated", true);
            model.addAttribute("username", authentication.getName());
        } else {
            model.addAttribute("authenticated", false);
        }
        return "index";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String register(Model model) {
        model.addAttribute("registerRequest", new RegisterRequest());
        return "register";
    }

    @PostMapping("/register")
    public String processRegister(
            @Valid @ModelAttribute("registerRequest") RegisterRequest request,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "register";
        }
        try {
            authService.register(request);
            redirectAttributes.addFlashAttribute("success", "Registration successful! Please sign in with your credentials.");
            return "redirect:/login?registered";
        } catch (Exception ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "register";
        }
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication) {
        if (!isAuthenticatedUser(authentication)) {
            return "redirect:/login";
        }
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (isAdmin) {
            return "redirect:/admin/dashboard";
        }
        boolean isSeller = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SELLER".equals(a.getAuthority()));
        if (isSeller) {
            return "redirect:/maintenance/dashboard";
        }
        boolean isBuyer = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_BUYER".equals(a.getAuthority()));
        if (isBuyer) {
            return "redirect:/resident/dashboard";
        }
        return "redirect:/";
    }

    @GetMapping("/profile")
    public String profile(Authentication authentication, Model model) {
        if (!isAuthenticatedUser(authentication)) {
            return "redirect:/login";
        }
        UserResponse user = userService.getUserByEmail(authentication.getName());
        UpdateProfileRequest updateRequest = UpdateProfileRequest.builder()
                .name(user.getName())
                .phone(user.getPhone())
                .build();
        model.addAttribute("user", user);
        model.addAttribute("updateProfileRequest", updateRequest);
        return "profile";
    }

    @PostMapping("/profile")
    public String updateProfile(
            Authentication authentication,
            @Valid @ModelAttribute("updateProfileRequest") UpdateProfileRequest request,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (!isAuthenticatedUser(authentication)) {
            return "redirect:/login";
        }
        if (bindingResult.hasErrors()) {
            model.addAttribute("user", userService.getUserByEmail(authentication.getName()));
            return "profile";
        }
        try {
            userService.updateProfile(authentication.getName(), request);
            redirectAttributes.addFlashAttribute("success", "Your profile has been updated.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/profile";
    }

    private boolean isAuthenticatedUser(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }
}
