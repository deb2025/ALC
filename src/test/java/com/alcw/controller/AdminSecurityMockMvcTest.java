package com.alcw.controller;

import com.alcw.config.SecurityConfig;
import com.alcw.exception.AdminAuthException;
import com.alcw.exception.GlobalExceptionHandler;
import com.alcw.model.User;
import com.alcw.repository.AdminRepository;
import com.alcw.service.AdminAllowlistService;
import com.alcw.service.AdminAuthService;
import com.alcw.service.BlogService;
import com.alcw.service.EventRegistrationService;
import com.alcw.service.EventService;
import com.alcw.service.GoogleTokenVerifier;
import com.alcw.service.UserDetailsServiceImpl;
import com.alcw.util.ApiRateLimitFilter;
import com.alcw.util.JwtAuthenticationFilter;
import com.alcw.util.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.data.mongo.MongoDataAutoConfiguration;
import org.springframework.boot.autoconfigure.mongo.MongoAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = AdminSecurityMockMvcTest.TestConfig.class)
@TestPropertySource(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration=900000",
        "jwt.issuer=test-issuer",
        "app.security.cors.allowed-origins=http://localhost:5173, https://*.vercel.app",
        "app.security.rate-limit.max-requests-per-minute=100",
        "app.admin.google.client-id=test-client-id",
        "app.admin.allowed-emails=admin@example.com",
        "app.admin.legacy-login.enabled=true"
})
class AdminSecurityMockMvcTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {MongoAutoConfiguration.class, MongoDataAutoConfiguration.class})
    @Import({
            AdminController.class,
            AdminEventController.class,
            BlogController.class,
            EventController.class,
            GlobalExceptionHandler.class,
            SecurityConfig.class,
            JwtAuthenticationFilter.class,
            ApiRateLimitFilter.class,
            JwtUtil.class,
            AdminAuthService.class,
            AdminAllowlistService.class
    })
    static class TestConfig {}

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private GoogleTokenVerifier googleTokenVerifier;

    @MockitoBean
    private AdminRepository adminRepository;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @MockitoBean
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @MockitoBean
    private EventService eventService;

    @MockitoBean
    private EventRegistrationService eventRegistrationService;

    @MockitoBean
    private BlogService blogService;

    @Test
    void adminRoutes_rejectUnauthenticatedRequestsWith401() throws Exception {
        mockMvc.perform(get("/api/admin/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/admin/events/search"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/blogs/json")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminRoutes_rejectRegularUserTokenWith403() throws Exception {
        User regularUser = new User();
        regularUser.setEmail("member@example.com");
        regularUser.setVerified(true);
        when(userDetailsService.loadUserByUsername("member@example.com")).thenReturn(regularUser);

        String userToken = jwtUtil.generateToken(regularUser);

        mockMvc.perform(get("/api/admin/me")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(get("/api/admin/events/search")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void googleLogin_andAdminAccessWorkEvenWhenSameEmailExistsAsRegularUser() throws Exception {
        when(googleTokenVerifier.verify("valid-google-token")).thenReturn(
                new GoogleTokenVerifier.VerifiedGoogleUser("sub-1", "admin@example.com", true, "Admin", null)
        );
        when(adminRepository.findByUsernameIgnoreCase("admin@example.com")).thenReturn(Optional.empty());

        User regularUser = new User();
        regularUser.setEmail("admin@example.com");
        regularUser.setVerified(true);
        when(userDetailsService.loadUserByUsername("admin@example.com")).thenReturn(regularUser);
        when(eventService.searchEvents(null, null)).thenReturn(Collections.emptyList());

        mockMvc.perform(post("/api/admin/google-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"valid-google-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@example.com"))
                .andExpect(jsonPath("$.token").isNotEmpty());

        String adminToken = jwtUtil.generateAdminToken("admin@example.com");

        mockMvc.perform(get("/api/admin/me")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.email").value("admin@example.com"));

        mockMvc.perform(get("/api/admin/events/search")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void googleLogin_returns401ForInvalidTokenAnd403ForUnauthorizedEmail() throws Exception {
        when(googleTokenVerifier.verify("bad-token"))
                .thenThrow(new AdminAuthException("Invalid or expired Google sign-in token. Please try again."));
        when(googleTokenVerifier.verify("stranger-token"))
                .thenReturn(new GoogleTokenVerifier.VerifiedGoogleUser("sub-2", "stranger@example.com", true, "Stranger", null));

        mockMvc.perform(post("/api/admin/google-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"bad-token\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/admin/google-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"stranger-token\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void publicBlogAndEventGetEndpoints_remainAccessible() throws Exception {
        when(blogService.getAllBlogs()).thenReturn(Collections.emptyList());
        when(eventService.searchEvents(null, null)).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/admin/auth-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.googleEnabled").value(true))
                .andExpect(jsonPath("$.legacyLoginEnabled").value(true));

        mockMvc.perform(get("/api/blogs"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/events"))
                .andExpect(status().isOk());
    }

    @Test
    void corsPreflight_allowsTrimmedConfiguredOriginsAndRejectsUnknownOrigin() throws Exception {
        mockMvc.perform(options("/api/admin/events/search")
                        .header("Origin", "https://alc-preview.vercel.app")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://alc-preview.vercel.app"));

        mockMvc.perform(options("/api/admin/events/search")
                        .header("Origin", "https://evil.example.com")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
