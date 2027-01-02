import type { ReactNode, Ref } from "react";
import { Icon } from "./Icon";
import ui from "./ui.module.css";

const tones = { success: ui.alertSuccess, info: "", warning: ui.alertWarning, risk: ui.alertRisk };

type Props = { tone?: keyof typeof tones; title: string; children?: ReactNode; ref?: Ref<HTMLDivElement> };

export function Alert({ tone = "info", title, children, ref }: Props) {
  return (
    <div ref={ref} tabIndex={-1} className={`${ui.alert} ${tones[tone]}`}>
      <Icon name={tone === "info" ? "info" : tone === "success" ? "check" : "warning"} size={22} />
      <div>
        <strong>{title}</strong>
        {children}
      </div>
    </div>
  );
}
