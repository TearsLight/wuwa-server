package com.imzako.wuwa.login;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.imzako.wuwa.config.WuwaProperties;

class ForceUpdateControllerTests {

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        WuwaProperties properties = new WuwaProperties(
                5500,
                "127.0.0.1",
                8800,
                Path.of("data"),
                "127.0.0.1",
                13100,
                "https://cdn.invalid/prod/client/");
        mvc = MockMvcBuilders.standaloneSetup(new ForceUpdateController(properties)).build();
    }

    @Test
    void servesNoUpdatePagesOnLoginPort() throws Exception {
        mvc.perform(get("/force_update/UpdateDesc.html")
                        .queryParam("platform", "Windows")
                        .queryParam("appVersion", "3.7.0")
                        .queryParam("patchVersion", "3.7.0")
                        .with(request -> {
                            request.setLocalPort(10001);
                            return request;
                        }))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<body></body>")));
    }

    @Test
    void reportsNoOptionalPackagesOnLoginPort() throws Exception {
        mvc.perform(get("/force_update/OptionalUpdate.json")
                        .with(request -> {
                            request.setLocalPort(10001);
                            return request;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.packageConfig").isArray())
                .andExpect(jsonPath("$.packageConfig").isEmpty());
    }

    @Test
    void doesNotExposeForceUpdatePagesOnConfigPort() throws Exception {
        mvc.perform(get("/force_update/UpdateJs.html")
                        .with(request -> {
                            request.setLocalPort(5500);
                            return request;
                        }))
                .andExpect(status().isNotFound());
    }
}
