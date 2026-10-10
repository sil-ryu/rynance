import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  output: "standalone",
  // node:sqlite is a Node builtin; keep server code on the Node runtime.
  serverExternalPackages: ["bcryptjs"],
};

export default nextConfig;
