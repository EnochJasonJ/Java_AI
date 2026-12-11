/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{js,jsx}"],
  theme: {
    extend: {
      colors: {
        ink: "#17182b",
        muted: "#6b7087",
        brand: {
          50: "#f1efff",
          100: "#e5e1ff",
          400: "#9b8cff",
          500: "#7868f7",
          600: "#6250e8",
          700: "#4e3bd1",
        },
        paper: "#f5f6fb",
        accent: "#b8aeff",
        aqua: "#45c5d8",
      },
      boxShadow: {
        panel: "0 18px 48px rgba(33, 31, 75, 0.10)",
        soft: "0 10px 28px rgba(33, 31, 75, 0.08)",
      },
      fontFamily: {
        sans: ["Inter Variable", "ui-sans-serif", "system-ui", "sans-serif"],
        display: ["Newsreader Variable", "Georgia", "serif"],
      },
    },
  },
  plugins: [],
};
