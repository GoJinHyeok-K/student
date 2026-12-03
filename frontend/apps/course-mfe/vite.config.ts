import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { federation } from "@module-federation/vite";
import { apiProxy, mfShared } from "../../mf-shared";

// course-mfe (remote, 6주차): 과정 목록·상세·관리 화면 (FR-01~03). shell이 remoteEntry.js로 불러간다
export default defineConfig(({ mode }) => ({
  // npm run build:deploy(--mode deploy)면 한 주소의 /mfe/course/ 아래에서 서비스한다 (Step 4, D-20)
  base: mode === "deploy" ? "/mfe/course/" : "/",
  server: { port: 3001, strictPort: true, proxy: apiProxy },
  preview: { port: 3001, strictPort: true, proxy: apiProxy },
  plugins: [
    react(),
    federation({
      name: "courseMfe", // shell의 remotes 키와 같아야 한다
      filename: "remoteEntry.js", // shell이 처음 읽는 진입 파일
      exposes: {
        "./CourseListPage": "./src/pages/CourseListPage.tsx",
        "./CourseDetailPage": "./src/pages/CourseDetailPage.tsx",
        "./AdminCoursePage": "./src/pages/AdminCoursePage.tsx",
      },
      shared: mfShared,
      dts: false,
    }),
  ],
}));
