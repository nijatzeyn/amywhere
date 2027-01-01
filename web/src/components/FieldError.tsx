import { Icon } from "./Icon";
import ui from "./ui.module.css";

export function FieldError({ id, children }: { id: string; children: string }) {
  return (
    <p id={id} className={ui.error}>
      <Icon name="warning" size={18} />
      <span>{children}</span>
    </p>
  );
}
