import {Button} from "@/components/ui/button";
import {RefreshCw} from "lucide-react";

interface RefreshButtonProps {
    onClick: () => void;
    isFetching: boolean;
}

export function RefreshButton({onClick, isFetching}: RefreshButtonProps) {
    return (
        <Button variant="outline" size="sm" onClick={onClick} disabled={isFetching}>
            <RefreshCw
                aria-hidden="true"
                className={`h-4 w-4 mr-2 ${isFetching ? "animate-spin" : ""}`}
            />
            更新
        </Button>
    );
}
