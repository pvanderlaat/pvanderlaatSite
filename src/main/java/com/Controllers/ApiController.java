package com;

import org.springframework.web.bind.annotation.*;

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
}
