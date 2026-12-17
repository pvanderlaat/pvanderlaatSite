package com.Controllers;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.core.io.Resource;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.io.FileSystemResource;
import java.util.Map;
import java.io.File;
import com.Data.Auth;
import com.Data.AuthCookie;
import java.io.IOException;
import com.Data.Resume;
import com.Data.Projects;
import com.Application;

@RestController
@RequestMapping("/api")
public class ApiController {
	@GetMapping({ "", "/", "/{suffix}", "/{suffix}/{project_id}" })
	public Object handleApi(
			@PathVariable(required = false) String suffix,
			@RequestParam(defaultValue = "empty") String name,
			@PathVariable(required = false, name = "project_id") String projectId,
			HttpServletRequest request) {
		if (suffix == null) {
			return "Default API endpoint";
		}
		switch (suffix) {
			case "authStatus":
				// Lets the page check the HttpOnly session cookie, which its scripts can't read.
				return Map.of("authStatus", AuthCookie.isSignedIn(request));
			case "resume":
				return Resume.getDataForResume();
			case "resumepdf":
				String pdfFilePath = Application.isDev ? "../resume/resume.pdf" : "/resume/resume.pdf";
				File pdfFile = new File(pdfFilePath);
				
				if (!pdfFile.exists()) {
					return ResponseEntity.ok()
							.contentType(MediaType.APPLICATION_JSON)
							.body(Map.of("message", "no pdf found"));
				}
				
				Resource resource = new FileSystemResource(pdfFile);
				
				HttpHeaders headers = new HttpHeaders();
				headers.setContentType(MediaType.APPLICATION_PDF);
				headers.setContentDispositionFormData("inline", "Phillip Vanderlaat Resume.pdf");
				// headers.add("Content-Disposition", "inline; filename=\"Phillip Vanderlaat Resume.pdf\"");
				
				return ResponseEntity.ok()
						.headers(headers)
						.body(resource);
			case "projects":
				if (projectId == null || projectId.isBlank()) {
					return Projects.getDataForProjects();
				} else {
					// Return specific project details if projectId is provided
					return Projects.getDataForProjectId(projectId);
				}
			case "projectImage":
				if (projectId == null || projectId.isBlank()) {
					return ResponseEntity.ok()
							.contentType(MediaType.APPLICATION_JSON)
							.body(Map.of("message", "no project ID provided"));
				} else {
					// Return specific project details if projectId is provided
					return Projects.getProjectImage(projectId);
				}
			default:
				break;
		}
		return "Unknown API endpoint";
	}

	/**
	 * Accept POST requests to /api, /api/ or /api/{suffix}.
	 * Expects structured form parameters describing the operation (operation, table, idField, idValue, etc.).
	 */
	@PostMapping({ "", "/", "/{suffix}", "/{suffix}/{project_id}" })
	public Object handleApiPost(@PathVariable(required = false) String suffix,
			@RequestParam(required = false) Map<String, String> params,
			@RequestParam(required = false, name = "file") MultipartFile file,
			HttpServletRequest request,
			HttpServletResponse response) {
		// Structured param handling for endpoints
		if (suffix == null) {
			return Map.of("error", "Missing endpoint suffix");
		}

		switch (suffix) {
			case "resume":
				if (!validate(request)) {
					return Map.of("error", "Unauthorized");
				}
				Resume.writeDataToResume(params);
				return Resume.getDataForResume();
			case "resumepdf":
				if (!validate(request)) {
					return Map.of("error", "Unauthorized");
				}
				if (file == null || file.isEmpty()) {
					return Map.of("error", "Missing file parameter");
				}
				
				try {
					// Write to /resume/resume.pdf instead of /resume.pdf for better permissions
					String pdfFilePath = Application.isDev ? "../resume" : "/resume";
					File dataDir = new File(pdfFilePath);
					if (!dataDir.exists()) {
						dataDir.mkdirs();
					}
					
					File pdfFile = new File(pdfFilePath + "/resume.pdf");
					
					// // If file exists, delete it first
					// if (pdfFile.exists()) {
					// 	pdfFile.delete();
					// }

					// file.transferTo(pdfFile);

					// --- NEW LOGIC: Load, Modify Metadata, and Save ---
                    try (PDDocument document = PDDocument.load(file.getInputStream())) {
                        PDDocumentInformation info = document.getDocumentInformation();
                        
                        // Set the title explicitly. This fixes the browser tab.
                        info.setTitle("Phillip Vanderlaat - Resume"); 
                        
                        // Optional: Clear other metadata that might leak info
                        info.setAuthor("Phillip Vanderlaat");
                        info.setCreator("Portfolio Server");
                        
                        document.setDocumentInformation(info);
                        
                        // Save directly to the destination
                        document.save(pdfFile);
                    }
                    // --------------------------------------------------
					
					return Map.of("success", true, "message", "PDF uploaded successfully");
				} catch (IOException e) {
					return Map.of("error", "Failed to write PDF file: " + e.getMessage());
				}
			case "auth":
				String password = params.get("password");
				if (password == null || password.isBlank()) {
					return Map.of("error", "Missing password parameter");
				} else if (Auth.isValidPassWord(password)) {
					// The token goes only into the HttpOnly cookie; the page just learns that it worked.
					response.addHeader(HttpHeaders.SET_COOKIE, AuthCookie.create(Auth.createNewBearerToken()));
					return Map.of("auth", true);
				} else {
					return Map.of("error", "Invalid password");
				}
			case "logout":
				if (AuthCookie.canWrite(request)) {
					Auth.clearToken();
				}
				response.addHeader(HttpHeaders.SET_COOKIE, AuthCookie.cleared());
				return Map.of("logout", true);
			case "projects":
			case "projectTechnologies":
				if (!validate(request)) {
					return Map.of("error", "Unauthorized");
				}
				Projects.writeDataToProjects(params);
				return Projects.getDataForProjects();
			case "projectImage":
				if (!validate(request)) {
					return Map.of("error", "Unauthorized");
				}
				if (file == null || file.isEmpty()) {
					return Map.of("error", "Missing file parameter");
				}
				String projectId = params.get("project_id");
				if (projectId == null || projectId.isBlank()) {
					return Map.of("error", "Missing project_id parameter");
				}
				try {
					Projects.uploadProjectImage(file, projectId);
					return Projects.getDataForProjects();
				} catch (IOException e) {
					return Map.of("error", "Failed to upload image: " + e.getMessage());
				}
			default:
				return Map.of("error", "Unknown API endpoint");
		}
	}

	private boolean validate(HttpServletRequest request) {
		return AuthCookie.canWrite(request);
	}
}
