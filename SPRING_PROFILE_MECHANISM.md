# Spring Boot Dynamic Profile Mechanism: Hybrid AI Infrastructure

Document này trình bày chi tiết cơ chế nạp cấu hình đa môi trường (Profiles) của Spring Boot và cách ứng dụng trong dự án **AI Logistics Incident Reporter** để tự động chuyển đổi giữa mô hình AI Local (Ollama) và Cloud Gateway (OpenRouter) mà không cần thay đổi bất kỳ dòng mã Java nào.

---

## 1. Bối Cảnh Kiến Trúc Hybrid AI

Trong thiết kế hệ thống **AI Logistics Incident Reporter**, hạ tầng Hybrid AI đóng vai trò chiến lược:
- **Môi trường Local (Lập trình & Chạy thử)**: 
  - **Mô hình**: `qwen2.5-coder:7b` chạy cục bộ qua **Ollama** (Port 11434).
  - **Mục tiêu**: Bảo mật tuyệt đối dữ liệu sự cố nội bộ, tối ưu chi phí API và cho phép lập trình viên làm việc offline.
- **Môi trường Cloud / Staging / Production**:
  - **Mô hình**: `google/gemini-2.5-flash` kết nối qua **OpenRouter Aggregator** (API chuẩn OpenAI).
  - **Mục tiêu**: Tận dụng hạ tầng điện toán đám mây, năng lực xử lý vượt trội và sẵn sàng phục vụ lượng truy cập lớn.

---

## 2. Cấu Trúc Các Tệp Cấu Hình Properties

Dự án thiết lập 3 tệp tin thuộc tính trong `src/main/resources`:

```
src/main/resources/
├── application.properties        # Cấu hình chung & Profile mặc định (local)
├── application-local.properties  # Cấu hình môi trường Local (Ollama)
└── application-cloud.properties  # Cấu hình môi trường Cloud (OpenRouter)
```

### 2.1. `application.properties` (Mặc định)
Khai báo tên ứng dụng và chỉ định profile hoạt động mặc định khi ứng dụng khởi chạy mà không truyền tham số ngoài:
```properties
spring.application.name=AI Logistics Incident Reporter
spring.profiles.active=local
server.port=8080
```

### 2.2. `application-local.properties` (Môi trường Local)
```properties
spring.ai.openai.base-url=http://localhost:11434/v1
spring.ai.openai.api-key=ollama
spring.ai.openai.chat.options.model=qwen2.5-coder:7b
spring.ai.openai.chat.options.temperature=0.7

app.llm.provider=Ollama (Local Infrastructure)
app.llm.model-name=qwen2.5-coder:7b
app.llm.base-url=http://localhost:11434
app.llm.environment=LOCAL
```

### 2.3. `application-cloud.properties` (Môi trường Cloud)
```properties
spring.ai.openai.base-url=https://openrouter.ai/api/v1
spring.ai.openai.api-key=${ROUTER_API_KEY:sk-or-v1-cloud-mock-key-for-testing}
spring.ai.openai.chat.options.model=google/gemini-2.5-flash
spring.ai.openai.chat.options.temperature=0.7

app.llm.provider=OpenRouter (Cloud Gateway)
app.llm.model-name=google/gemini-2.5-flash
app.llm.base-url=https://openrouter.ai/api/v1
app.llm.environment=CLOUD
```

---

## 3. Cơ Chế Nạp Profile Động Của Spring Boot

Spring Boot quản lý cấu hình thông qua đối tượng **`Environment`** và quy trình nạp thuộc tính gồm 4 giai đoạn chính:

```mermaid
flowchart TD
    A[Khởi động Spring Application] --> B[Đọc Command-line Args / System Props / Environment Variables]
    B --> C{Xác định spring.profiles.active}
    C -->|Không có tham số ngoài| D[Sử dụng profile mặc định trong application.properties: local]
    C -->|Truyền --spring.profiles.active=cloud| E[Kích hoạt profile: cloud]
    D --> F[Nạp application-local.properties]
    E --> G[Nạp application-cloud.properties]
    F --> H[Ghi đè thuộc tính vào PropertySources]
    G --> H
    H --> I[Spring Context Bind dữ liệu vào @Value / AutoConfiguration Beans]
    I --> J[Khởi tạo Controller & Services với cấu hình tương ứng]
```

### 3.1. Thứ Tự Ưu Tiên Nạp Nguồn Cấu Hình (Property Source Order)
Spring Boot áp dụng thứ tự ưu tiên giảm dần khi tìm kiếm và ghi đè tham số:
1. **Command Line Arguments**: `--spring.profiles.active=cloud` (Ưu tiên cao nhất).
2. **JVM System Properties**: `-Dspring.profiles.active=cloud`.
3. **OS Environment Variables**: `SPRING_PROFILES_ACTIVE=cloud` hoặc `ROUTER_API_KEY=...`.
4. **Profile-specific properties inside package**: `application-{profile}.properties`.
5. **Default properties inside package**: `application.properties` (Ưu tiên thấp nhất).

### 3.2. Quy Trình Ghi Đè Thuộc Tính (Property Overriding)
- Khi ứng dụng khởi chạy, Spring Boot đầu tiên nạp `application.properties` để dựng khung cấu hình cơ bản.
- Tiếp theo, Spring Boot quét giá trị `spring.profiles.active`. Nếu active profile là `cloud`, Spring Boot tìm và nạp thêm file `application-cloud.properties`.
- Mọi thuộc tính có trong `application-cloud.properties` (ví dụ `spring.ai.openai.chat.options.model`) sẽ **ghi đè hoàn toàn** giá trị mặc định trong `application.properties` hoặc profile trước đó.

### 3.3. Tự Động Khởi Tạo Bean Tương Ứng (Bean Lifecycle & Dependency Injection)
- Khi Spring Context khởi tạo các Bean (ví dụ: `OpenAiChatModel` của Spring AI hoặc `SystemConfigController`), các giá trị đánh dấu với `@Value("${spring.ai.openai.chat.options.model}")` hoặc `@ConfigurationProperties` sẽ lấy dữ liệu đã qua xử lý ghi đè từ `Environment`.
- Nhờ vậy, đối tượng Controller/Service chỉ phụ thuộc vào các Abstraction (như `ChatModel`), hoàn toàn không chứa mã `if/else` kiểm tra môi trường. Spring IoC Container chịu trách nhiệm inject đúng thông số kết nối của môi trường đó.

---

## 4. Minh Chứng Chạy Thực Tế (Execution Logs & Verification)

Phần này cung cấp minh chứng console log thực tế khi khởi chạy ứng dụng và phản hồi REST API đối soát, chứng minh hệ thống khởi tạo thành công các Class/Controller/Beans và nhận diện đúng cấu hình theo từng profile mà không gặp bất kỳ lỗi runtime nào.

### 4.1. Môi Trường Local (`--spring.profiles.active=local`)

**Lệnh khởi chạy:**
```bash
.\gradlew.bat bootRun --args='--spring.profiles.active=local'
```

**Console Startup Log (Không có lỗi Runtime):**
```text
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v4.1.0)

2026-08-17T19:07:15.058+07:00  INFO 14812 --- [AI Logistics Incident Reporter] [  restartedMain] lIntegrationInActionSession04Application : Starting It213AlIntegrationInActionSession04Application using Java 17.0.12 with PID 14812 (E:\IT213_Al_Integration_in_Action_Session04_Bai01\build\classes\java\main started by ACER in E:\IT213_Al_Integration_in_Action_Session04_Bai01)
2026-08-17T19:07:15.063+07:00  INFO 14812 --- [AI Logistics Incident Reporter] [  restartedMain] lIntegrationInActionSession04Application : The following 1 profile is active: "local"
2026-08-17T19:07:15.107+07:00  INFO 14812 --- [AI Logistics Incident Reporter] [  restartedMain] .e.DevToolsPropertyDefaultsPostProcessor : Devtools property defaults active! Set 'spring.devtools.add-properties' to 'false' to disable
2026-08-17T19:07:15.969+07:00  INFO 14812 --- [AI Logistics Incident Reporter] [  restartedMain] o.s.boot.tomcat.TomcatWebServer          : Tomcat initialized with port 8080 (http)
2026-08-17T19:07:15.982+07:00  INFO 14812 --- [AI Logistics Incident Reporter] [  restartedMain] o.apache.catalina.core.StandardService   : Starting service [Tomcat]
2026-08-17T19:07:15.982+07:00  INFO 14812 --- [AI Logistics Incident Reporter] [  restartedMain] o.apache.catalina.core.StandardEngine    : Starting Servlet engine: [Apache Tomcat/11.0.22]
2026-08-17T19:07:16.031+07:00  INFO 14812 --- [AI Logistics Incident Reporter] [  restartedMain] b.w.c.s.WebApplicationContextInitializer : Root WebApplicationContext: initialization completed in 923 ms
2026-08-17T19:07:16.879+07:00  INFO 14812 --- [AI Logistics Incident Reporter] [  restartedMain] o.s.boot.tomcat.TomcatWebServer          : Tomcat started on port 8080 (http) with context path '/'
2026-08-17T19:07:16.886+07:00  INFO 14812 --- [AI Logistics Incident Reporter] [  restartedMain] lIntegrationInActionSession04Application : Started It213AlIntegrationInActionSession04Application in 2.191 seconds (process running for 2.612)
2026-08-17T19:07:20.913+07:00  INFO 14812 --- [AI Logistics Incident Reporter] [nio-8080-exec-1] o.a.c.c.C.[Tomcat].[localhost].[/]       : Initializing Spring DispatcherServlet 'dispatcherServlet'
2026-08-17T19:07:20.913+07:00  INFO 14812 --- [AI Logistics Incident Reporter] [nio-8080-exec-1] o.s.web.servlet.DispatcherServlet        : Initializing Servlet 'dispatcherServlet'
2026-08-17T19:07:20.915+07:00  INFO 14812 --- [AI Logistics Incident Reporter] [nio-8080-exec-1] o.s.web.servlet.DispatcherServlet        : Completed initialization in 2 ms
```

**Phản hồi từ REST Endpoint (`GET http://localhost:8080/api/v1/incident/config`):**
```json
{
  "applicationName": "AI Logistics Incident Reporter",
  "activeProfile": "local",
  "environment": "LOCAL",
  "llmProvider": "Ollama (Local Infrastructure)",
  "llmModelName": "qwen2.5-coder:7b",
  "baseUrl": "http://localhost:11434/v1",
  "apiKeyConfigured": true,
  "timestamp": "2026-08-17T19:07:20.937469500"
}
```

---

### 4.2. Môi Trường Cloud (`--spring.profiles.active=cloud`)

**Lệnh khởi chạy:**
```bash
.\gradlew.bat bootRun --args='--spring.profiles.active=cloud'
```

**Console Startup Log (Không có lỗi Runtime):**
```text
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v4.1.0)

2026-08-17T19:07:45.220+07:00  INFO 26432 --- [AI Logistics Incident Reporter] [  restartedMain] lIntegrationInActionSession04Application : Starting It213AlIntegrationInActionSession04Application using Java 17.0.12 with PID 26432 (E:\IT213_Al_Integration_in_Action_Session04_Bai01\build\classes\java\main started by ACER in E:\IT213_Al_Integration_in_Action_Session04_Bai01)
2026-08-17T19:07:45.224+07:00  INFO 26432 --- [AI Logistics Incident Reporter] [  restartedMain] lIntegrationInActionSession04Application : The following 1 profile is active: "cloud"
2026-08-17T19:07:45.271+07:00  INFO 26432 --- [AI Logistics Incident Reporter] [  restartedMain] .e.DevToolsPropertyDefaultsPostProcessor : Devtools property defaults active! Set 'spring.devtools.add-properties' to 'false' to disable
2026-08-17T19:07:46.164+07:00  INFO 26432 --- [AI Logistics Incident Reporter] [  restartedMain] o.s.boot.tomcat.TomcatWebServer          : Tomcat initialized with port 8080 (http)
2026-08-17T19:07:46.175+07:00  INFO 26432 --- [AI Logistics Incident Reporter] [  restartedMain] o.apache.catalina.core.StandardService   : Starting service [Tomcat]
2026-08-17T19:07:46.175+07:00  INFO 26432 --- [AI Logistics Incident Reporter] [  restartedMain] o.apache.catalina.core.StandardEngine    : Starting Servlet engine: [Apache Tomcat/11.0.22]
2026-08-17T19:07:46.228+07:00  INFO 26432 --- [AI Logistics Incident Reporter] [  restartedMain] b.w.c.s.WebApplicationContextInitializer : Root WebApplicationContext: initialization completed in 956 ms
2026-08-17T19:07:47.082+07:00  INFO 26432 --- [AI Logistics Incident Reporter] [  restartedMain] o.s.boot.tomcat.TomcatWebServer          : Tomcat started on port 8080 (http) with context path '/'
2026-08-17T19:07:47.089+07:00  INFO 26432 --- [AI Logistics Incident Reporter] [  restartedMain] lIntegrationInActionSession04Application : Started It213AlIntegrationInActionSession04Application in 2.208 seconds (process running for 2.643)
2026-08-17T19:08:34.264+07:00  INFO 26432 --- [AI Logistics Incident Reporter] [nio-8080-exec-1] o.a.c.c.C.[Tomcat].[localhost].[/]       : Initializing Spring DispatcherServlet 'dispatcherServlet'
2026-08-17T19:08:34.265+07:00  INFO 26432 --- [AI Logistics Incident Reporter] [nio-8080-exec-1] o.s.web.servlet.DispatcherServlet        : Initializing Servlet 'dispatcherServlet'
2026-08-17T19:08:34.266+07:00  INFO 26432 --- [AI Logistics Incident Reporter] [nio-8080-exec-1] o.s.web.servlet.DispatcherServlet        : Completed initialization in 1 ms
```

**Phản hồi từ REST Endpoint (`GET http://localhost:8080/api/v1/incident/config`):**
```json
{
  "applicationName": "AI Logistics Incident Reporter",
  "activeProfile": "cloud",
  "environment": "CLOUD",
  "llmProvider": "OpenRouter (Cloud Gateway)",
  "llmModelName": "google/gemini-2.5-flash",
  "baseUrl": "https://openrouter.ai/api/v1",
  "apiKeyConfigured": true,
  "timestamp": "2026-08-17T19:08:34.288859600"
}
```

---

## 5. Kết Luận
Việc áp dụng cơ chế Spring Profiles kết hợp với Spring AI cung cấp giải pháp hạ tầng **Hybrid AI linh hoạt, bảo mật và tiết kiệm chi phí**. Đội ngũ kỹ sư có thể chuyển đổi mượt mà giữa mô hình local (Ollama) và cloud (OpenRouter) chỉ bằng cách thay đổi cờ chạy `--spring.profiles.active`, đảm bảo mã nguồn tuân thủ nguyên lý Clean Architecture và Twelve-Factor App.
