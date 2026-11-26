import { defineConfig } from 'vite';
import path from 'path';

// Bundles Assets/main.js (which imports site.css and site.js) into the Spring Boot static resources:
//   src/main/resources/static/dist/js/main.min.js and src/main/resources/static/dist/css/main.min.css.
// The file names are fixed, because the layout
// (templates/shared/layout.html) links to them by name; cache busting is done by Spring's resource chain.
// Run `pnpm install && pnpm build` before `mvn spring-boot:run` or `mvn package` (the Dockerfile does this too).
export default defineConfig({
  root: './Assets',
  base: '/',
  build: {
    outDir: '../src/main/resources/static/dist',
    emptyOutDir: true,
    manifest: true,
    rollupOptions: {
      input: {
        main: path.resolve(import.meta.dirname, 'Assets/main.js')
      },
      output: {
        entryFileNames: 'js/[name].min.js',
        chunkFileNames: 'js/[name]-[hash].js',
        assetFileNames: (assetInfo) => {
          if (assetInfo.name.endsWith('.css')) {
            return 'css/[name].min[extname]';
          }
          return 'assets/[name]-[hash][extname]';
        }
      }
    }
  },
  server: {
    port: 7005,
    strictPort: true,
    hmr: {
      protocol: 'ws',
      host: 'localhost'
    }
  }
});
