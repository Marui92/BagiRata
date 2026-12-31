import type { Metadata } from "next";

export const metadata: Metadata = {
  title: "BagiRata Cloud API",
  description: "Backend Auth, Cloud Sync, dan AI Proxy untuk aplikasi split bill BagiRata.",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="id">
      <body
        style={{
          margin: 0,
          fontFamily: "-apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif",
          background: "#F5F9FC",
          color: "#0F172A",
        }}
      >
        {children}
      </body>
    </html>
  );
}
