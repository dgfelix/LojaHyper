import { Outlet } from "react-router-dom";
import TopMenu from "@/components/top-menu";

export function Layout() {
  return (
    <>
      <TopMenu />
      {/* paddingTop compensa a altura do TopMenu (fixed). */}
      {/* isolation: isolate cria um novo contexto para o main, impedindo que */}
      {/* z-index locais dos filhos "escapem" e sobreponham o menu fixo. */}
      <main style={{ paddingTop: "70px", isolation: "isolate", position: "relative", zIndex: 0 }}>
        <Outlet />
      </main>
    </>
  );
}