package com.Controllers;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.core.io.Resource;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.springframework.core.io.FileSystemResource;
import java.util.Map;
import java.io.File;
import java.io.IOException;
import com.Data.Resume;
import com.Data.Projects;

@RestController
@RequestMapping("/api")
public class ApiController {
	@GetMapping({ "", "/", "/{suffix}", "/{suffix}/{project_id}" })
	public Object handleApi(
			@PathVariable(required = false) String suffix,
			@RequestParam(defaultValue = "empty") String name,
			@PathVariable(required = false, name = "project_id") String projectId) {
		if (suffix == null) {
			return "Default API endpoint";
		}
		switch (suffix) {
			case "resume":
				return Resume.getDataForResume();
			case "resumepdf":
				File pdfFile = new File("/resume/resume.pdf");
				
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
			@RequestParam(required = false, name = "file") MultipartFile file) {
		// Structured param handling for endpoints
		if (suffix == null) {
			return Map.of("error", "Missing endpoint suffix");
		}

		switch (suffix) {
			case "resume":
				Resume.writeDataToResume(params);
				return Resume.getDataForResume();
			case "resumepdf":
				if (file == null || file.isEmpty()) {
					return Map.of("error", "Missing file parameter");
				}
				
				try {
					// Write to /resume/resume.pdf instead of /resume.pdf for better permissions
					File dataDir = new File("/resume");
					if (!dataDir.exists()) {
						dataDir.mkdirs();
					}
					
					File pdfFile = new File("/resume/resume.pdf");
					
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
			case "projects":
			case "projectTechnologies":
				Projects.writeDataToProjects(params);
				return Projects.getDataForProjects();
			default:
				return Map.of("error", "Unknown API endpoint");
		}
	}
}
