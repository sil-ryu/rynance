import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "Rynance API",
  description: "Backend for the Rynance Android app",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
