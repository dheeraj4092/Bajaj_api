package com.example.demo;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.HashMap;
import java.util.Map;

@SpringBootApplication
public class DemoApplication implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }

    @Override
    public void run(String... args) throws Exception {
        triggerWebhookFlow();
    }

    private void triggerWebhookFlow() {
        final String generatorEndpoint = "https://bfhldevapigw.healthrx.co.in/hiring/generateWebhook/JAVA";

        RestTemplate restTemplate = new RestTemplate();

        Map<String, String> payload = new HashMap<>();
        payload.put("name", "John Doe");
        payload.put("regNo", "REG12347");
        payload.put("email", "john@example.com");

        HttpHeaders generatorHeaders = new HttpHeaders();
        generatorHeaders.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, String>> generatorRequest = new HttpEntity<>(payload, generatorHeaders);

        ResponseEntity<Map> generatorResponse =
                restTemplate.postForEntity(generatorEndpoint, generatorRequest, Map.class);

        Map<?, ?> responseBody = generatorResponse.getBody();
        System.out.println("Response: " + responseBody);

        String webhookUrl = (String) responseBody.get("webhook");
        String accessToken = (String) responseBody.get("accessToken");

        String finalQuery = """
                WITH HighEarners AS (
                    SELECT DISTINCT p.EMP_ID
                    FROM PAYMENTS p
                    WHERE p.AMOUNT > 70000
                ),
                EmployeeDetails AS (
                    SELECT
                        e.EMP_ID,
                        e.FIRST_NAME,
                        e.LAST_NAME,
                        e.DOB,
                        e.DEPARTMENT,
                        d.DEPARTMENT_NAME,
                        d.DEPARTMENT_ID,
                        TIMESTAMPDIFF(YEAR, e.DOB, CURDATE()) AS age
                    FROM EMPLOYEE e
                    JOIN DEPARTMENT d ON e.DEPARTMENT = d.DEPARTMENT_ID
                    WHERE e.EMP_ID IN (SELECT EMP_ID FROM HighEarners)
                ),
                RankedEmployees AS (
                    SELECT
                        *,
                        ROW_NUMBER() OVER (
                            PARTITION BY DEPARTMENT_ID
                            ORDER BY EMP_ID
                        ) AS rn
                    FROM EmployeeDetails
                ),
                DepartmentAgg AS (
                    SELECT
                        DEPARTMENT_ID,
                        DEPARTMENT_NAME,
                        AVG(age) AS AVERAGE_AGE,
                        GROUP_CONCAT(
                            CONCAT(FIRST_NAME, ' ', LAST_NAME)
                            ORDER BY EMP_ID
                            SEPARATOR ', '
                        ) AS EMPLOYEE_LIST_RAW
                    FROM RankedEmployees
                    WHERE rn <= 10
                    GROUP BY DEPARTMENT_ID, DEPARTMENT_NAME
                )
                SELECT
                    DEPARTMENT_NAME,
                    ROUND(AVERAGE_AGE, 2) AS AVERAGE_AGE,
                    EMPLOYEE_LIST_RAW AS EMPLOYEE_LIST
                FROM DepartmentAgg
                ORDER BY DEPARTMENT_ID DESC;
                """;

        submitSolution(webhookUrl, accessToken, finalQuery);
    }

    private void submitSolution(String webhookUrl, String accessToken, String query) {
        RestTemplate restTemplate = new RestTemplate();

        HttpHeaders submissionHeaders = new HttpHeaders();
        submissionHeaders.setContentType(MediaType.APPLICATION_JSON);
        submissionHeaders.add("Authorization", accessToken);

        Map<String, String> submissionBody = new HashMap<>();
        submissionBody.put("finalQuery", query);

        HttpEntity<Map<String, String>> submissionRequest = new HttpEntity<>(submissionBody, submissionHeaders);

        ResponseEntity<String> response = restTemplate.postForEntity(webhookUrl, submissionRequest, String.class);

        System.out.println("Webhook response: " + response.getBody());
    }
}
