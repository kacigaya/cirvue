import type { Metadata, Viewport } from "next";
import localFont from "next/font/local";
import "./globals.css";

const sans = localFont({
  src: "./fonts/google-sans-flex.woff2",
  weight: "300 800",
  display: "swap",
  variable: "--font-sans",
});

const description =
  "A private alternative to Circle to Search for Android. Cirvue reads your screen on the device and searches DuckDuckGo.";

export const metadata: Metadata = {
  metadataBase: new URL("https://kacigaya.github.io/"),
  title: "Cirvue: a private alternative to Circle to Search",
  description,
  icons: { icon: `${process.env.BASE_PATH}/logo.svg` },
  openGraph: {
    title: "Cirvue",
    description,
    type: "website",
  },
};

export const viewport: Viewport = {
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#F4FBF8" },
    { media: "(prefers-color-scheme: dark)", color: "#0E1513" },
  ],
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" className={sans.variable}>
      <body>
        <script dangerouslySetInnerHTML={{ __html: `document.documentElement.classList.add("js")` }} />
        {children}
      </body>
    </html>
  );
}
