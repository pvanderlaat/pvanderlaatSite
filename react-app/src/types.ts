export interface Experience {
    experience_id: number;
    role: string;
    company: string;
    duration: string;
    description: string;
    order_text: string | number | null;
}

export interface Education {
    education_id: number;
    degree: string;
    school: string;
    duration: string;
}

export interface Skill {
    skill_id: number;
    label: string;
}

export interface ResumeData {
    name: string;
    title: string;
    shortSummary: string;
    summary: string;
    experience: Experience[];
    education: Education[];
    skills: Skill[];
}

export interface Project {
    project_id: number | string;
    title: string;
    category: string;
    short_description: string;
    long_description: string;
    technologies: string;
    image_url?: string;
}
