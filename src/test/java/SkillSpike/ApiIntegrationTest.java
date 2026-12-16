package SkillSpike;

import SkillSpike.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class ApiIntegrationTest {

    @Autowired WebApplicationContext context;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    String json(Object o) {
        return mapper.writeValueAsString(o);
    }

    JsonNode body(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        return mapper.readTree(r.andReturn().getResponse().getContentAsString());
    }

    String register(String name) throws Exception {
        var r = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", name, "email", name + "@x.com", "password", "password123"))))
                .andExpect(status().isCreated());
        return body(r).get("token").asString();
    }

    String login(String id, String pw) throws Exception {
        var r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("usernameOrEmail", id, "password", pw)))).andExpect(status().isOk());
        return body(r).get("token").asString();
    }

    static String uniq() {
        return "u" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Test
    void passwordsAreStoredAsBcryptAndLoginWorks() throws Exception {
        String name = uniq();
        register(name);
        String hash = users.findByUsername(name).orElseThrow().getPassword();
        assertThat(hash).startsWith("$2").isNotEqualTo("password123");
        assertThat(encoder.matches("password123", hash)).isTrue();

        String token = login(name + "@x.com", "password123");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value(name))
                .andExpect(jsonPath("$.password").doesNotExist());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("usernameOrEmail", name, "password", "wrong-password"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointsNeedAValidToken() throws Exception {
        mvc.perform(get("/api/dashboard/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard/me").header("Authorization", "Bearer garbage"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Invalid token"));
        mvc.perform(get("/api/problems")).andExpect(status().isOk());
    }

    @Test
    void usersCannotSeeOthersOrUseAdminApis() throws Exception {
        String a = register(uniq());
        String bName = uniq();
        register(bName);
        Long bId = users.findByUsername(bName).orElseThrow().getId();
        mvc.perform(get("/api/users/" + bId).header("Authorization", "Bearer " + a)).andExpect(status().isForbidden());
        mvc.perform(get("/api/users").header("Authorization", "Bearer " + a)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/problems/1").header("Authorization", "Bearer " + a)).andExpect(status().isForbidden());
    }

    @Test
    void hiddenTestsAreNotExposed() throws Exception {
        var r = mvc.perform(get("/api/problems/pair-with-target-sum")).andExpect(status().isOk());
        JsonNode d = body(r);
        assertThat(d.get("examples").size()).isEqualTo(2);
        assertThat(d.has("testCases")).isFalse();
    }

    @Test
    void submitFlowUpdatesProgress() throws Exception {
        String token = register(uniq());
        Long id = body(mvc.perform(get("/api/problems/staircase-ways"))).get("id").asLong();
        String code = new String(getClass().getResourceAsStream("/reference/staircase-ways.java").readAllBytes());

        mvc.perform(post("/api/problems/" + id + "/run").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code", code, "language", "java"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.cases.length()").value(2));

        mvc.perform(post("/api/problems/" + id + "/submit").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code", code))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED"));

        mvc.perform(post("/api/problems/" + id + "/submit").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code", "public class Main {"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPILATION_ERROR"));

        mvc.perform(get("/api/dashboard/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solvedCount").value(1))
                .andExpect(jsonPath("$.totalSubmissions").value(2))
                .andExpect(jsonPath("$.acceptanceRate").value(50.0))
                .andExpect(jsonPath("$.currentStreak").value(1));

        mvc.perform(get("/api/submissions/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void adminCanManageProblemsAndTests() throws Exception {
        String admin = login("admin", "admin12345");
        var problem = Map.of("title", "Add Two Numbers " + uniq(), "description", "Print a+b",
                "difficulty", "EASY", "category", "Math",
                "testCases", java.util.List.of(
                        Map.of("input", "1 2", "expectedOutput", "3", "sample", true),
                        Map.of("input", "5 5", "expectedOutput", "10", "sample", false)));
        var created = body(mvc.perform(post("/api/admin/problems").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(json(problem))).andExpect(status().isCreated()));
        long id = created.get("problem").get("id").asLong();
        assertThat(created.get("testCases").size()).isEqualTo(2);

        mvc.perform(post("/api/admin/problems/" + id + "/testcases").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("input", "0 0", "expectedOutput", "0", "sample", false))))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/problems?category=Math")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mvc.perform(delete("/api/admin/problems/" + id).header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/problems/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void validationErrorsAreReadable() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "x", "email", "bad", "password", "1"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    // ------------------------------------------------------------ collaboration rooms

    @Test
    void roomsCanBeCreatedSharedAndSaved() throws Exception {
        String alice = register(uniq());
        String bob = register(uniq());
        var room = body(mvc.perform(post("/api/rooms").header("Authorization", "Bearer " + alice)
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("problemSlug", "staircase-ways"))))
                .andExpect(status().isCreated()));
        String code = room.get("code").asString();
        assertThat(room.get("content").asString()).contains("static long ways");
        assertThat(room.get("problemSlug").asString()).isEqualTo("staircase-ways");

        // Anyone logged in with the link can open it; anonymous users cannot.
        mvc.perform(get("/api/rooms/" + code).header("Authorization", "Bearer " + bob)).andExpect(status().isOk());
        mvc.perform(get("/api/rooms/" + code)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/rooms/nosuchroom").header("Authorization", "Bearer " + bob)).andExpect(status().isNotFound());

        // Only the collab server (with the internal key) can save the live document.
        mvc.perform(put("/api/internal/rooms/" + code + "/content").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("content", "hacked")))).andExpect(status().isForbidden());
        mvc.perform(put("/api/internal/rooms/" + code + "/content").header("X-Internal-Key", "test-collab-key")
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("content", "// saved"))))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/rooms/" + code).header("Authorization", "Bearer " + bob))
                .andExpect(jsonPath("$.content").value("// saved"));

        // Bob submits the shared code; the submission is his.
        String ref = new String(getClass().getResourceAsStream("/reference/staircase-ways.java").readAllBytes());
        mvc.perform(post("/api/rooms/" + code + "/submit").header("Authorization", "Bearer " + bob)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code", ref))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED"));
        mvc.perform(get("/api/dashboard/me").header("Authorization", "Bearer " + bob))
                .andExpect(jsonPath("$.solvedCount").value(1));
        mvc.perform(get("/api/rooms/mine").header("Authorization", "Bearer " + alice))
                .andExpect(jsonPath("$[0].code").value(code));
    }

    @Test
    void blankRoomRunsWithCustomInput() throws Exception {
        String token = register(uniq());
        String code = body(mvc.perform(post("/api/rooms").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("title", "Pair practice")))))
                .get("code").asString();
        String echo = "import java.util.*; public class Main { public static void main(String[] a) { "
                + "System.out.println(new Scanner(System.in).nextInt() * 2); } }";
        mvc.perform(post("/api/rooms/" + code + "/run").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code", echo))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/rooms/" + code + "/run").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code", echo, "customInput", "21"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cases[0].actual").value("42\n"));
        mvc.perform(post("/api/rooms/" + code + "/submit").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code", echo))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyOneRunAtATimePerRoom() throws Exception {
        String alice = register(uniq());
        String bob = register(uniq());
        String code = body(mvc.perform(post("/api/rooms").header("Authorization", "Bearer " + alice)
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of())))).get("code").asString();
        String slow = "public class Main { public static void main(String[] a) throws Exception { "
                + "Thread.sleep(1200); System.out.println(\"done\"); } }";
        var req = json(Map.of("code", slow, "customInput", "x"));

        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        java.util.concurrent.Callable<Integer> a = () -> mvc.perform(post("/api/rooms/" + code + "/run")
                .header("Authorization", "Bearer " + alice).contentType(MediaType.APPLICATION_JSON).content(req))
                .andReturn().getResponse().getStatus();
        java.util.concurrent.Callable<Integer> b = () -> {
            Thread.sleep(300); // start while Alice's run is still going
            return mvc.perform(post("/api/rooms/" + code + "/run")
                    .header("Authorization", "Bearer " + bob).contentType(MediaType.APPLICATION_JSON).content(req))
                    .andReturn().getResponse().getStatus();
        };
        var fa = pool.submit(a);
        var fb = pool.submit(b);
        assertThat(java.util.List.of(fa.get(), fb.get())).containsExactly(200, 409);
        pool.shutdown();
    }

    // ------------------------------------------------------------ languages

    @Test
    void submissionsWorkInOtherLanguages() throws Exception {
        String token = register(uniq());
        mvc.perform(get("/api/languages")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[3].id").value("python"));

        var problem = body(mvc.perform(get("/api/problems/staircase-ways")));
        assertThat(problem.get("starterCodes").get("python").asString()).contains("sys.stdin");
        assertThat(problem.get("starterCodes").get("java").asString()).contains("static long ways");

        String py = new String(getClass().getResourceAsStream("/reference-python/staircase-ways.py").readAllBytes());
        long id = problem.get("id").asLong();
        mvc.perform(post("/api/problems/" + id + "/submit").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code", py, "language", "python"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.language").value("python"));
        mvc.perform(post("/api/problems/" + id + "/run").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code", py, "language", "cobol"))))
                .andExpect(status().isBadRequest());

        // A C++ room starts from the C++ template and runs C++.
        var room = body(mvc.perform(post("/api/rooms").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("language", "cpp")))));
        assertThat(room.get("language").asString()).isEqualTo("cpp");
        assertThat(room.get("content").asString()).contains("#include");
        String cpp = "#include <iostream>\nint main(){ int x; std::cin >> x; std::cout << x * 3 << std::endl; }";
        mvc.perform(post("/api/rooms/" + room.get("code").asString() + "/run").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", cpp, "language", "cpp", "customInput", "14"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cases[0].actual").value("42\n"));
    }
}
