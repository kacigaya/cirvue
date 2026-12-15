import type { ReactNode } from "react";
import { DownloadCard } from "./download";
import { Reveal } from "./reveal";
import { REPO, latestDownloads, type Downloads } from "./release";

const base = process.env.BASE_PATH;
const repoUrl = `https://github.com/${REPO}`;
const fileUrl = (path: string) => `${repoUrl}/blob/main/${path}`;

const iconProps = {
  viewBox: "0 0 24 24",
  fill: "none",
  stroke: "currentColor",
  strokeWidth: 2,
  strokeLinecap: "round",
  strokeLinejoin: "round",
} as const;

const FEATURES: { name: string; text: string; accent: string; icon: ReactNode }[] = [
  {
    name: "Circle to search",
    text: "Hold the power button over any app. Draw a circle, drag a box, or tap a line of text to pick what you want to search.",
    accent: "a1",
    icon: (
      <svg {...iconProps} aria-hidden="true" focusable="false">
        <path d="M4,16c3,-6 6,-9 8,-7s-3,6 0,7 5,-3 8,-6" />
      </svg>
    ),
  },
  {
    name: "Read text",
    text: "PP-OCRv6 reads 50 languages on your phone. Copy the lines, search them, or pick one of up to three suggestions.",
    accent: "a2",
    icon: (
      <svg {...iconProps} aria-hidden="true" focusable="false">
        <path d="M4,6h10M9,6v12M14,12h6M17,12v6" />
      </svg>
    ),
  },
  {
    name: "Name objects",
    text: "When the selection has little text, Gemma 4 or SmolVLM2 names products, brands, places, and plants. It says “Could be” when no text confirms the name.",
    accent: "a3",
    icon: (
      <svg {...iconProps} aria-hidden="true" focusable="false">
        <path d="M9,18h6M10,21h4" />
        <path d="M12,3a6,6 0 0,0 -3.5,10.9c0.6,0.5 1,1.2 1,2.1h5c0,-0.9 0.4,-1.6 1,-2.1A6,6 0 0,0 12,3z" />
      </svg>
    ),
  },
  {
    name: "Camera and gallery",
    text: "Search from a new photo or from an image in your gallery. Cirvue reads the digits under a barcode and searches for the code.",
    accent: "a1",
    icon: (
      <svg {...iconProps} aria-hidden="true" focusable="false">
        <path d="M4,8h3l2,-3h6l2,3h3v11H4z" />
        <path d="M15.5,13a3.5,3.5 0 1,1 -7,0a3.5,3.5 0 1,1 7,0" />
      </svg>
    ),
  },
  {
    name: "Review first",
    text: "Edit the query before the search opens. A query with an email address, a long number, or long screen text always waits for you.",
    accent: "a2",
    icon: (
      <svg {...iconProps} aria-hidden="true" focusable="false">
        <path d="M2.5,12C4.5,8 8,5.5 12,5.5S19.5,8 21.5,12C19.5,16 16,18.5 12,18.5S4.5,16 2.5,12z" />
        <path d="M15,12a3,3 0 1,1 -6,0a3,3 0 1,1 6,0" />
      </svg>
    ),
  },
  {
    name: "Search by image",
    text: "Open DuckDuckGo web, image, or shopping results. To find similar images, share the selected part with an app that you pick.",
    accent: "a3",
    icon: (
      <svg {...iconProps} aria-hidden="true" focusable="false">
        <path d="M11,4H7a3,3 0 0,0 -3,3v10a3,3 0 0,0 3,3h10a3,3 0 0,0 3,-3v-4" />
        <path d="M4,17l4.5,-4.5 7.5,7.5" />
        <path d="M20,7a3,3 0 1,1 -6,0a3,3 0 1,1 6,0" />
        <path d="M21.5,10.5l-1.6,-1.6" />
      </svg>
    ),
  },
];

const SERVICES = [
  {
    name: "DuckDuckGo",
    href: "https://duckduckgo.com/",
    use: "Search",
    sent: "The text query, after you see it when it looks private",
  },
  {
    name: "Hugging Face",
    href: "https://huggingface.co/",
    use: "Model downloads you start",
    sent: "Requests for the model files",
  },
];

function fallbackDownloads(): Downloads {
  return {
    tag: "",
    notesUrl: `${repoUrl}/releases`,
    publishedAt: null,
    prerelease: false,
    apk: { url: `${repoUrl}/releases/latest`, size: 0 },
    checksumsUrl: null,
  };
}

export default async function Home() {
  const d = await latestDownloads(process.env.GITHUB_TOKEN).catch(fallbackDownloads);
  return (
    <>
      <div className="amb-layer" aria-hidden="true">
        <div className="amb a" />
        <div className="amb b" />
        <div className="amb c" />
      </div>
      <Reveal />

      <header className="top">
        <div className="bar">
          <a className="brand" href={`${base}/`}>
            <img src={`${base}/logo.svg`} alt="" width={40} height={40} />
            Cirvue
          </a>
          <a className="nav-cta" href={repoUrl}>
            Source code
          </a>
        </div>
      </header>

      <main>
        <section className="hero" aria-labelledby="title">
          <div className="hero-text rv">
            <h1 id="title">
              A <span className="hl">private</span> alternative to Circle to Search.
            </h1>
            <p className="lead">
              Circle, box, or tap part of the screen. Cirvue reads it on your phone and searches DuckDuckGo. No account,
              no Google Play services, no image upload.
            </p>

            <DownloadCard initial={d} />
          </div>
        </section>

        <section className="features" aria-labelledby="features-title">
          <div className="head rv">
            <h2 id="features-title">What it does</h2>
          </div>
          <dl className="grid">
            {FEATURES.map((f) => (
              <div key={f.name} className={`card rv pop ${f.accent}`}>
                <span className="ico" aria-hidden="true">
                  {f.icon}
                </span>
                <dt>{f.name}</dt>
                <dd>{f.text}</dd>
              </div>
            ))}
          </dl>
          <p className="aside rv">
            Material 3 Expressive, in light and dark themes with Material You colors. Apps that block screenshots stay
            blocked.
          </p>
        </section>

        <section className="privacy" aria-labelledby="privacy-title">
          <div className="privacy-inner">
            <div className="head rv">
              <h2 id="privacy-title">What leaves your phone</h2>
            </div>
            <p className="rv">
              Cirvue uploads no image. Screenshots and photos stay in memory, and Cirvue drops them when the screen
              closes. Only the text query leaves your phone, and only to DuckDuckGo. Search opens in your browser
              through Custom Tabs, with no tracking parameters. The app sends requests to two services only:
            </p>
            <div className="table-wrap rv pop">
              <table>
                <thead>
                  <tr>
                    <th scope="col">Service</th>
                    <th scope="col">Use</th>
                    <th scope="col">Data sent</th>
                  </tr>
                </thead>
                <tbody>
                  {SERVICES.map((s) => (
                    <tr key={s.name}>
                      <th scope="row">
                        <a href={s.href}>{s.name}</a>
                      </th>
                      <td data-label="Use">{s.use}</td>
                      <td data-label="Data sent">{s.sent}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <p className="rv">
              An image leaves Cirvue only when you tap <b>Search by image</b> and pick an app in the Android share
              sheet. Read the <a href={`${repoUrl}/blob/main/README.md#privacy`}>privacy section of the README</a>.
            </p>
          </div>
        </section>

        <section className="install" aria-labelledby="install-title">
          <div className="head rv">
            <h2 id="install-title">Install</h2>
          </div>
          <ol className="steps">
            <li className="rv pop">
              <span>
                On your Android phone, select <a href="#download">Download APK</a>.
              </span>
            </li>
            <li className="rv pop">
              <span>Open the file. If Android asks, allow installs from your browser or file manager.</span>
            </li>
            <li className="rv pop">
              <span>Open Cirvue and set it as your digital assistant app. Then download the models on Home.</span>
            </li>
            <li className="rv pop">
              <span>Hold the power button or the home handle over any app to search your screen.</span>
            </li>
          </ol>
        </section>
      </main>

      <footer>
        <div className="cols">
          <div>
            <p className="credits">
              Text recognition: <a href="https://huggingface.co/PaddlePaddle/PP-OCRv6_small_rec_onnx">PP-OCRv6</a> on{" "}
              <a href="https://onnxruntime.ai">ONNX Runtime</a>. Visual recognition:{" "}
              <a href="https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF">Gemma 4 E2B</a> and{" "}
              <a href="https://huggingface.co/ggml-org/SmolVLM2-500M-Video-Instruct-GGUF">SmolVLM2</a> on{" "}
              <a href="https://github.com/ggml-org/llama.cpp">llama.cpp</a>. Typeface: Google Sans Flex,{" "}
              <a href="https://github.com/google/fonts/tree/main/ofl/googlesansflex">SIL Open Font License 1.1</a>.
            </p>
            <p>Cirvue is not affiliated with Google.</p>
          </div>
          <ul className="links">
            <li>
              <a href={repoUrl}>Source code</a>
            </li>
            <li>
              <a href={fileUrl("docs/ARCHITECTURE.md")}>Architecture</a>
            </li>
            <li>
              <a href={`${repoUrl}/releases`}>All releases</a>
            </li>
          </ul>
        </div>
      </footer>
    </>
  );
}
