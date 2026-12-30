import type { ReactNode, Ref } from "react";
import { Icon } from "./Icon";
import ui from "./ui.module.css";

type Props = { tone?: "info" | "risk"; title: string; children?: ReactNode; ref?: Ref<HTMLDivElement> };

export function Alert({ tone = "info", title, children, ref }: Props) {
  return (
    <div ref={ref} tabIndex={-1} className={`${ui.alert} ${tone === "risk" ? ui.alertRisk : ""}`}>
      <Icon name={tone === "risk" ? "warning" : "info"} size={22} />
      <div>
        <strong>{title}</strong>
        {children}
      </div>
    </div>
  );
}
