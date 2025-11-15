package com;

import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ApiController {
	@GetMapping({ "", "/", "/{suffix}" })
	public Object handleApi(@PathVariable(required = false) String suffix,
			@RequestParam(defaultValue = "empty") String name) {
		if (suffix == null) {
			return "Default API endpoint";
		}
		switch (suffix) {
			case "resume":
				return Resume.getDataForResume();
			// Add support for deep linking to project details page.
			case "projects":
				return Projects.getDataForProjects();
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
	@PostMapping({ "", "/", "/{suffix}" })
	public Object handleApiPost(@PathVariable(required = false) String suffix,
			@RequestParam(required = false, name = "sql") String sql,
			@RequestParam(required = false, name = "sqlQuery") String sqlQuery) {
		String sqlToExecute = sql != null ? sql : sqlQuery;

		if (sqlToExecute == null || sqlToExecute.isBlank()) {
			return Map.of("error", "Missing 'sql' or 'sqlQuery' parameter");
		}

		// If a suffix is provided, check routes we support and invoke the query.
		if (suffix == null) {
			// No suffix: treat as a general SQL execution request
			Database.writeSqlQuery(sqlToExecute);
			return Map.of("status", "executed");
		}

		switch (suffix) {
			case "resume":
				Database.writeSqlQuery(sqlToExecute);
				return Map.of("status", "executed", "target", "resume");
			case "projects":
				Database.writeSqlQuery(sqlToExecute);
				return Map.of("status", "executed", "target", "projects");
			default:
				return Map.of("error", "Unknown API endpoint");
		}
	}
}
