package com.Controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.Data.AuthCookie;
import com.Data.Resume;
import com.Data.Projects;

@Controller
public class ClientForwardController {

    private final String indexHtmlTemplate;
    private final ObjectMapper objectMapper;

    private Map<String, Object> getInitialData(String initialPath) {
        Map<String, Object> data = new HashMap<>();
        switch (initialPath) {
            case "/resume":
                data = Resume.getDataForResume(data);
                break;
            case "/projects":
                data = Projects.getDataForProjects(data);
                break;
            case "/auth":
                break;
            default:
                // Check if the path matches "/projects/{number}"
                if (initialPath.matches("^/projects/\\d+$")) {
                    data = Projects.getDataForProjects(data);
                } else {
                    data.put("response", "Undefined path");
                }
                break;
        }
        return data;
    }


    /**
     * This helps us manipulate the DOM before it's sent to the client.
     * Constructs the controller, reading the index.html file once to be used as a
     * template
     * for each request. It also injects the ObjectMapper for JSON serialization.
     *
     * @param indexHtml    A resource pointing to the static index.html file.
     * @param objectMapper Spring's default JSON serializer.
     * @throws IOException if the index.html file cannot be read.
     */
    public ClientForwardController(
            @Value("classpath:/static/index.html") Resource indexHtml,
            ObjectMapper objectMapper) throws IOException {

        try (InputStream inputStream = indexHtml.getInputStream()) {
            this.indexHtmlTemplate = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
            this.objectMapper = objectMapper;
        }
    }

    /**
     * Handle the requests that should be forwarded to react.
     */
    @RequestMapping(value = { "/", "/home", "/resume", "/projects", "/project", "/auth",
            "/projects/*", "/spin", "/stats", "/admin/telemetry" }, produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String resolvePathWithData(HttpServletRequest request, HttpServletResponse response) throws JsonProcessingException {
        // Get the requested path (e.g., "/home", "/projects/123").
        String requestPath = request.getRequestURI();

        // 1. Create a data object with request-specific information.
        Map<String, Object> data = new HashMap<>(getInitialData(requestPath));

        // Whether this browser holds a valid admin session, so a newly opened tab shows the
        // admin controls straight away. The page differs per visitor, so shared caches mustn't keep it.
        data.put("signedIn", AuthCookie.isSignedIn(request));
        response.setHeader("Cache-Control", "private, no-cache");

        // 2. Parse the HTML template using Jsoup.
        Document doc = Jsoup.parse(this.indexHtmlTemplate);

        // 3. Serialize the data to a JSON string and create the script content.
        String jsonData = this.objectMapper.writeValueAsString(data);
        Element script = new Element("script").html("window.__INITIAL_DATA__ = " + jsonData);

        // 4. Inject the script into the <head> and return the full HTML.
        doc.head().appendChild(script);

        return doc.html();
    }
}