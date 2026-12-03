/** api-client 테스트: 토큰 처리(auth.ts). Jest + jsdom (localStorage, window 이벤트) */
module.exports = {
  testEnvironment: 'jsdom',
  roots: ['<rootDir>/src'],
  transform: {
    '^.+\.tsx?$': ['ts-jest', { tsconfig: { module: 'commonjs', esModuleInterop: true, isolatedModules: true } }],
  },
  // jsdom 환경에서 axios의 ESM 빌드를 고르면 Jest가 읽지 못하므로 CommonJS 빌드로 고정한다
  moduleNameMapper: { '^axios$': '<rootDir>/../../node_modules/axios/dist/node/axios.cjs' },
};
