/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{js,jsx}"],
  theme: {
    extend: {
      colors: {
        ink: "#28251f",
        muted: "#6d665c",
        brand: {
          50: "#f8eee8",
          100: "#eed7ca",
          400: "#cf8f73",
          500: "#b55f43",
          600: "#963f2d",
          700: "#723021",
        },
        paper: "#f4efe6",
        accent: "#d3a75c",
        aqua: "#7c8b71",
        sidebar: {
          DEFAULT: "#292620",
          elevated: "#3b352d",
          text: "#f3eee4",
          muted: "#c7bba7",
          faint: "#a1947e",
        },
        success: {
          50: "#eef1e8",
          100: "#d7dfcd",
          400: "#819174",
          700: "#455a42",
        },
      },
      boxShadow: {
        panel: "0 18px 48px rgba(41, 38, 32, 0.10)",
        soft: "0 10px 28px rgba(41, 38, 32, 0.08)",
      },
      fontFamily: {
        sans: ["Inter Variable", "ui-sans-serif", "system-ui", "sans-serif"],
        display: ["Newsreader Variable", "Georgia", "serif"],
      },
    },
  },
  plugins: [],
};
