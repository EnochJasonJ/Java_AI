/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{js,jsx}"],
  theme: {
    extend: {
      colors: {
        ink: "#172033",
        muted: "#7f899d",
        brand: {
          50: "#eff2ff",
          100: "#dfe5ff",
          500: "#6878f5",
          600: "#5264e8",
          700: "#414fc5",
        },
      },
      boxShadow: {
        panel: "0 18px 55px rgba(31, 45, 80, 0.08)",
        soft: "0 8px 26px rgba(31, 45, 80, 0.07)",
      },
      fontFamily: {
        sans: ["Inter", "ui-sans-serif", "system-ui", "sans-serif"],
      },
    },
  },
  plugins: [],
};
