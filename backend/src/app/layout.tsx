import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "BagiRata Cloud & Admin CMS",
  description: "Backend Auth, Cloud Sync, AI Token Analytics, dan Manajemen Langganan BagiRata.",
  icons: {
    icon: "/bagirata-mark.png",
  },
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="id">
      <head>
        <link rel="preconnect" href="https://fonts.googleapis.com" />
        <link rel="preconnect" href="https://fonts.gstatic.com" crossOrigin="anonymous" />
        <link
          rel="stylesheet"
          href="https://fonts.googleapis.com/css2?family=JetBrains+Mono:wght@400;500;600&family=Plus+Jakarta+Sans:wght@400;500;600;700;800&display=swap"
        />
      </head>
      <body>{children}</body>
    </html>
  );
}
