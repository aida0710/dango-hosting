import type {LucideIcon} from "lucide-react";
import type {ReactNode} from "react";

interface PageHeaderProps {
    icon?: LucideIcon;
    title: string;
    description?: string;
    children?: ReactNode;
}

export function PageHeader({icon: Icon, title, description, children}: PageHeaderProps) {
    return (
        <div className="dango-fade-in flex items-center justify-between">
            <div className="space-y-1">
                <div className="flex items-center gap-2">
                    {Icon && <Icon className="h-6 w-6 text-primary"/>}
                    <h2 className="text-2xl font-bold tracking-tight">{title}</h2>
                </div>
                {description && (
                    <p className="text-muted-foreground">{description}</p>
                )}
            </div>
            {children && <div className="flex items-center gap-2">{children}</div>}
        </div>
    );
}
