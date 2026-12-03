import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { federation } from "@module-federation/vite";
import { apiProxy, mfShared } from "../../mf-shared";

// shell (host, 6주차). 업무 화면은 remote 두 개에서 실행 중에 불러온다.
// npm run build:deploy(--mode deploy)면 한 주소로 배포: remote를 같은 서버의 /mfe/<이름>/remoteEntry.js에서 받는다 (Step 4, D-20)
export default defineConfig(({ mode }) => {
  const deploy = mode === "deploy";
  const entry = (port: number, path: string) =>
    deploy
      ? `/mfe/${path}/remoteEntry.js`
      : `http://localhost:${port}/remoteEntry.js`;
  return {
    server: { port: 3000, strictPort: true, proxy: apiProxy },
    preview: { port: 3000, strictPort: true, proxy: apiProxy },
    plugins: [
      react(),
      federation({
        name: "shell",
        remotes: {
          courseMfe: {
            type: "module",
            name: "courseMfe",
            entry: entry(3001, "course"),
          },
          enrollmentMfe: {
            type: "module",
            name: "enrollmentMfe",
            entry: entry(3002, "enrollment"),
          },
        },
        shared: mfShared,
        dts: false,
      }),
    ],
  };
});
