package com;

import org.springframework.web.bind.annotation.*;
import java.util.Map;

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
	 * Accepts form data parameters: either "sql" or "sqlQuery" key
	 * whose value is the SQL string to execute via Database.writeSqlQuery.
	 */
	@PostMapping({ "", "/", "/{suffix}", "/{suffix}/{project_id}" })
	public Object handleApiPost(@PathVariable(required = false) String suffix,
			@RequestParam(required = false, name = "sql") String sql,
			@RequestParam(required = false, name = "sqlQuery") String sqlQuery) {
		String sqlToExecute = sql != null ? sql : sqlQuery;

		if (sqlToExecute == null || sqlToExecute.isBlank()) {
			return Map.of("error", "Missing 'sql' or 'sqlQuery' parameter");
		}

		switch (suffix) {
			case "resume":
				Resume.writeDataToResume(sqlToExecute);
				return Resume.getDataForResume();
			case "projects", "projectTechnologies":
				Projects.writeDataToProjects(sqlToExecute);
				return Projects.getDataForProjects();
			default:
				return Map.of("error", "Unknown API endpoint");
		}
	}
}
