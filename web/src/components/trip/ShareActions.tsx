"use client";

import { useTranslations } from "next-intl";
import { useEffect, useRef, useState, useSyncExternalStore } from "react";
import ui from "../ui.module.css";

type Props = { title: string; url: string; image: string; fileName: string };

const subscribe = () => () => {};
const canShare = () => "share" in navigator;

export function ShareActions({ title, url, image, fileName }: Props) {
  const t = useTranslations("share");
  const shareable = useSyncExternalStore(subscribe, canShare, () => false);
  const file = useRef<File | null>(null);
  const [message, setMessage] = useState("");

  // Loaded in advance: browsers refuse to share if too much time passes after the click.
  useEffect(() => {
    if (!shareable) return;
    fetch(image)
      .then(async (response) => {
        if (response.ok) file.current = new File([await response.blob()], fileName, { type: "image/png" });
      })
      .catch(() => {});
  }, [shareable, image, fileName]);

  async function share() {
    const files = file.current ? [file.current] : [];
    const withFile = files.length > 0 && navigator.canShare?.({ files });
    try {
      await navigator.share({ title, url, ...(withFile && { files }) });
    } catch {
      // The person closed the share menu.
    }
  }

  async function copy() {
    try {
      await navigator.clipboard.writeText(url);
      setMessage(t("copied"));
    } catch {
      setMessage(t("copyFailed", { url }));
    }
  }

  return (
    <>
      {shareable && (
        <button type="button" className={ui.button} onClick={share}>
          {t("share")}
        </button>
      )}
      <a href={image} download={fileName} className={`${ui.button} ${ui.secondary}`}>
        {t("download")}
      </a>
      <button type="button" className={`${ui.button} ${ui.secondary}`} onClick={copy}>
        {t("copy")}
      </button>
      <p role="status" style={{ overflowWrap: "anywhere" }}>
        {message}
      </p>
    </>
  );
}
