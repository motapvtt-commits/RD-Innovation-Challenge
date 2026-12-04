package com.codenova.backend.fallback;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * A fixed dictionary of common tech and soft skills. Gives every spelling of a skill one key
 * ({@code "ReactJS"} and {@code "React.js"} both become {@code "react"}) and a competency domain.
 * A key is the lower-case name with any {@code .js} suffix removed.
 */
@Component
public class SkillDictionary {

    public static final String OTHER_DOMAIN = "Other";

    private static final String FRONTEND = "Frontend Development";
    private static final String BACKEND = "Backend Development";
    private static final String DATA = "Data & Databases";
    private static final String CLOUD = "Cloud & DevOps";
    private static final String MOBILE = "Mobile Development";
    private static final String AI = "AI & Machine Learning";
    private static final String SECURITY = "Security";
    private static final String TESTING = "Testing & Quality";
    public static final String SOFT_DOMAIN = "Soft Skills";

    private final List<SkillEntry> entries;
    private final Map<String, SkillEntry> byKey = new HashMap<>();
    private final Map<String, String> keyBySpelling = new HashMap<>();

    public SkillDictionary() {
        List<SkillEntry> all = new ArrayList<>();

        add(all, FRONTEND, "language", "JavaScript|js|ecmascript|es6", "TypeScript|ts", "HTML|html5", "CSS|css3",
                "Sass|scss");
        add(all, FRONTEND, "framework", "React|reactjs|react.js", "Angular|angularjs|angular.js", "Vue.js|vue|vuejs",
                "Svelte", "Next.js|nextjs", "Nuxt.js|nuxt|nuxtjs", "Redux", "jQuery", "Tailwind CSS|tailwind|tailwindcss",
                "Bootstrap", "Material UI|mui", "Three.js|threejs", "D3.js|d3|d3js");
        add(all, FRONTEND, "tool", "Webpack", "Vite", "Figma", "Storybook");
        add(all, FRONTEND, "methodology", "Web Accessibility|accessibility|wcag|a11y", "Responsive Design|responsive web design");

        add(all, BACKEND, "language", "Java", "Python", "Go|golang", "Rust", "C#|csharp|c sharp", "C++|cpp", "C",
                "PHP", "Ruby", "Scala", "Elixir", "Perl");
        add(all, BACKEND, "framework", "Spring Boot|springboot|spring-boot", "Spring Framework|spring|spring mvc",
                "Hibernate|jpa", "Django", "Flask", "FastAPI", "Node.js|nodejs|node", "Express.js|expressjs",
                "NestJS|nest.js", ".NET|dotnet|.net core|asp.net|asp.net core", "Laravel",
                "Ruby on Rails|rails|ror");
        add(all, BACKEND, "tool", "GraphQL", "gRPC", "Kafka|apache kafka", "RabbitMQ", "Maven", "Gradle",
                "OpenAPI|swagger", "Git", "GitHub");
        add(all, BACKEND, "methodology", "REST APIs|rest|rest api|restful|restful apis|rest api design",
                "Microservices|microservice|microservices architecture", "Object-Oriented Programming|oop|object oriented programming",
                "Design Patterns", "System Design|software architecture", "Event-Driven Architecture|event driven architecture");

        add(all, DATA, "language", "SQL", "R|r programming");
        add(all, DATA, "database", "MySQL", "PostgreSQL|postgres|psql", "Oracle Database|oracle|oracle db",
                "SQL Server|mssql|microsoft sql server", "SQLite", "MongoDB|mongo", "Redis", "Cassandra|apache cassandra",
                "DynamoDB|amazon dynamodb", "Elasticsearch|elastic search", "Neo4j", "MariaDB", "Snowflake",
                "BigQuery|google bigquery");
        add(all, DATA, "tool", "Apache Spark|spark|pyspark", "Hadoop|apache hadoop", "Airflow|apache airflow", "dbt",
                "Power BI|powerbi", "Tableau", "Excel|microsoft excel|ms excel");
        add(all, DATA, "framework", "Pandas", "NumPy");
        add(all, DATA, "methodology", "ETL|etl pipelines", "Data Modeling|data modelling", "Data Warehousing|data warehouse",
                "Data Analysis|data analytics", "Database Design");

        add(all, CLOUD, "cloud", "AWS|amazon web services|amazon aws", "Azure|microsoft azure",
                "Google Cloud|gcp|google cloud platform", "AWS Lambda", "Amazon S3|aws s3", "Amazon EC2|ec2|aws ec2",
                "Heroku", "Vercel", "Firebase");
        add(all, CLOUD, "tool", "Docker|docker compose", "Kubernetes|k8s", "Terraform", "Ansible", "Jenkins",
                "GitHub Actions", "GitLab CI|gitlab|gitlab ci/cd", "Helm", "Prometheus", "Grafana", "Nginx",
                "CloudFormation|aws cloudformation", "OpenShift", "Argo CD|argocd", "Linux", "Bash|shell scripting");
        add(all, CLOUD, "methodology", "CI/CD|ci cd|continuous integration|continuous delivery|continuous deployment",
                "Infrastructure as Code|iac", "DevOps", "Site Reliability Engineering|sre", "Observability|monitoring",
                "Serverless");

        add(all, MOBILE, "language", "Swift", "Objective-C|objective c|objc", "Kotlin", "Dart");
        add(all, MOBILE, "framework", "Android|android development", "iOS|ios development", "SwiftUI", "Flutter",
                "React Native|react-native", "Xamarin", "Ionic", "Jetpack Compose");

        add(all, AI, "methodology", "Machine Learning|ml", "Deep Learning", "Natural Language Processing|nlp",
                "Computer Vision", "Large Language Models|llm|llms", "Generative AI|genai|gen ai", "Prompt Engineering",
                "MLOps", "Data Science", "Statistics", "Reinforcement Learning");
        add(all, AI, "framework", "TensorFlow", "PyTorch", "Keras", "scikit-learn|sklearn|scikit learn", "OpenCV",
                "LangChain", "Hugging Face|huggingface", "XGBoost");
        add(all, AI, "tool", "Jupyter|jupyter notebook");

        add(all, SECURITY, "methodology", "Cybersecurity|cyber security|information security|infosec",
                "OWASP|owasp top 10", "OAuth|oauth2|oauth 2.0", "Penetration Testing|pentesting|pen testing",
                "Network Security", "Identity and Access Management|iam", "Cryptography|encryption",
                "Vulnerability Assessment", "SSL/TLS|tls|ssl", "Secure Coding");
        add(all, SECURITY, "tool", "JWT|json web tokens", "SIEM");
        add(all, SECURITY, "framework", "Spring Security");
        add(all, SECURITY, "domain", "ISO 27001");

        add(all, TESTING, "methodology", "Unit Testing|unit tests", "Test Automation|automation testing|automated testing",
                "Test-Driven Development|tdd|test driven development", "Integration Testing",
                "Quality Assurance|qa", "Code Review|code reviews", "Performance Testing|load testing");
        add(all, TESTING, "tool", "JUnit|junit5|junit 5", "Mockito", "Selenium", "Cypress", "Jest", "Playwright",
                "Postman", "pytest", "JMeter|apache jmeter", "SonarQube");

        add(all, SOFT_DOMAIN, "soft_skill", "Communication|communication skills", "Teamwork|team player|collaboration",
                "Leadership|team leadership", "Problem Solving|problem-solving", "Time Management",
                "Mentoring|mentorship|coaching", "Stakeholder Management", "Critical Thinking", "Adaptability",
                "Presentation Skills|presentations", "Technical Writing|documentation");
        add(all, SOFT_DOMAIN, "methodology", "Agile|agile methodologies|agile development", "Scrum", "Kanban",
                "Project Management");
        add(all, SOFT_DOMAIN, "tool", "Jira", "Confluence");

        for (SkillEntry entry : all) {
            String key = keyOf(entry.name());
            if (byKey.putIfAbsent(key, entry) != null) {
                throw new IllegalStateException("Duplicate skill " + entry.name());
            }
            keyBySpelling.put(clean(entry.name()), key);
            keyBySpelling.put(key, key);
        }
        for (SkillEntry entry : all) {
            String key = keyOf(entry.name());
            for (String alias : entry.aliases()) {
                String previous = keyBySpelling.putIfAbsent(clean(alias), key);
                if (previous != null && !previous.equals(key)) {
                    throw new IllegalStateException("Alias " + alias + " is used by two skills");
                }
            }
        }
        this.entries = Collections.unmodifiableList(all);
    }

    /** Lower-case, trimmed, single-spaced, then mapped through the aliases to one key per skill. */
    public String normalize(String name) {
        String cleaned = clean(name);
        return keyBySpelling.getOrDefault(cleaned, cleaned);
    }

    public Optional<SkillEntry> find(String name) {
        return Optional.ofNullable(byKey.get(normalize(name)));
    }

    public String domainOf(String name) {
        return find(name).map(SkillEntry::domain).orElse(OTHER_DOMAIN);
    }

    public List<SkillEntry> entries() {
        return entries;
    }

    /** Lower-case, trimmed and single-spaced; null becomes "". */
    public static String clean(String text) {
        if (text == null) {
            return "";
        }
        return text.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static String keyOf(String name) {
        String cleaned = clean(name);
        return cleaned.endsWith(".js") ? cleaned.substring(0, cleaned.length() - 3) : cleaned;
    }

    private static void add(List<SkillEntry> out, String domain, String category, String... specs) {
        for (String spec : specs) {
            String[] parts = spec.split("\\|");
            out.add(new SkillEntry(parts[0], category, domain, Arrays.asList(parts).subList(1, parts.length)));
        }
    }
}
