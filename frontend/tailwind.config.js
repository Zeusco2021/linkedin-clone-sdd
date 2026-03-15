/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        linkedin: {
          blue:       '#0077B5',
          'blue-dark':'#005885',
          'blue-light':'#0a66c2',
          green:      '#057642',
          orange:     '#f5a623',
          bg:         '#f3f2ef',
          card:       '#ffffff',
          border:     '#e0dfdc',
          text:       '#191919',
          'text-secondary': '#666666',
        },
      },
      fontFamily: {
        sans: ['-apple-system', 'BlinkMacSystemFont', 'Segoe UI', 'Roboto', 'sans-serif'],
      },
      boxShadow: {
        card: '0 0 0 1px rgba(0,0,0,.08), 0 4px 4px rgba(0,0,0,.04)',
      },
    },
  },
  plugins: [require('@tailwindcss/forms')],
}
