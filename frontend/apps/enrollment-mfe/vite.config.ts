import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { federation } from "@module-federation/vite";
import { apiProxy, mfShared } from "../../mf-shared";

// enrollment-mfe (remote, 6주차): 신청 버튼, 내 신청 내역, 명단·수료 (FR-04~08). shell이 remoteEntry.js로 불러간다
export default defineConfig(({ mode }) => ({
  // npm run build:deploy(--mode deploy)면 한 주소의 /mfe/enrollment/ 아래에서 서비스한다 (Step 4, D-20)
  base: mode === "deploy" ? "/mfe/enrollment/" : "/",
  server: { port: 3002, strictPort: true, proxy: apiProxy },
  preview: { port: 3002, strictPort: true, proxy: apiProxy },
  plugins: [
    react(),
    federation({
      name: "enrollmentMfe", // shell의 remotes 키와 같아야 한다
      filename: "remoteEntry.js",
      exposes: {
        "./EnrollButton": "./src/components/EnrollButton.tsx",
        "./MyEnrollmentsPage": "./src/pages/MyEnrollmentsPage.tsx",
        "./RosterPage": "./src/pages/RosterPage.tsx",
      },
      shared: mfShared,
      dts: false,
    }),
  ],
}));
