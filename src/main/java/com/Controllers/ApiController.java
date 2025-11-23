package com.Controllers;

import org.springframework.web.bind.annotation.*;
import java.util.Map;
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
			@RequestParam Map<String, String> params) {
		// Structured param handling for endpoints
		if (suffix == null) {
			return Map.of("error", "Missing endpoint suffix");
		}

		switch (suffix) {
			case "resume":
				Resume.writeDataToResume(params);
				return Resume.getDataForResume();
			case "projects":
			case "projectTechnologies":
				Projects.writeDataToProjects(params);
				return Projects.getDataForProjects();
			default:
				return Map.of("error", "Unknown API endpoint");
		}
	}
}
