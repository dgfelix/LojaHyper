import { useContext } from "react";
import { useLocation, Navigate, Outlet } from "react-router-dom";
import { AuthContext } from "@/context/AuthContext";
import type { Role } from "@/commons/types";

interface RequireAuthProps {
  roles?: Role[];
}

export function RequireAuth({ roles }: RequireAuthProps = {}) {
  const { authenticated, hasRole } = useContext(AuthContext);
  const location = useLocation();

  if (!authenticated) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (roles && roles.length > 0 && !hasRole(roles)) {
    return <Navigate to="/" state={{ from: location }} replace />;
  }

  return <Outlet />;
}
