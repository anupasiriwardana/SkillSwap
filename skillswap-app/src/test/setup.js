// Runs before every test file (see `test.setupFiles` in vite.config.js).
import '@testing-library/jest-dom/vitest'; // adds toBeInTheDocument(), toHaveValue(), ...
import { afterEach } from 'vitest';
import { cleanup } from '@testing-library/react';

afterEach(() => {
  cleanup(); // unmount whatever the test rendered, so tests never see each other's DOM
  localStorage.clear();
});
