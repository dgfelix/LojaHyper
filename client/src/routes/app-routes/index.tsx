import { Route, Routes } from "react-router-dom";
import { LoginPage } from "@/pages/login";
import { RegisterPage } from "@/pages/register";
import { HomePage } from "@/pages/home";
import { RequireAuth } from "@/components/require-auth";
import { Layout } from "@/components/layout";
import { CategoryListPage } from "@/pages/category-list";
import { CategoryFormPage } from "@/pages/category-form";
import { ProductListPage } from "@/pages/product-list";
import { ProductFormPage } from "@/pages/product-form";
import { ProductDetailPage } from "@/pages/product-detail";
import { CartPage } from "@/pages/cart";
import { PaymentPage } from "@/pages/payment";
import { OrdersPage } from "@/pages/orders";
import { AdminUsersPage } from "@/pages/admin/users";
import { AdminDashboardPage } from "@/pages/admin/dashboard";
import { AdminOrdersPage } from "@/pages/admin/orders";
import { AdminOrderDetailPage } from "@/pages/admin/order-detail";

export function AppRoutes() {
  return (
    <Routes>
      <Route path="/" element={<Layout />}>
        {/* public routes */}

        <Route index element={<HomePage/>} />
        <Route path="login" element={<LoginPage />} />
        <Route path="register" element={<RegisterPage />} />

        <Route path="/categories" element={<CategoryListPage />} />
        <Route path="/categories/new" element={<CategoryFormPage />} />
        <Route path="/categories/:id" element={<CategoryFormPage />} />

        <Route path="/products" element={<ProductListPage />} />
        <Route path="/products/new" element={<ProductFormPage />} />
        <Route path="/products/:id" element={<ProductFormPage />} />

        <Route path="/productsdetail/:id" element={<ProductDetailPage />} />
        <Route path="/cart" element={<CartPage />} />

        {/* protected routes */}
        <Route element={<RequireAuth />}>
          <Route path="/payment" element={<PaymentPage />} />
          <Route path="/orders" element={<OrdersPage />} />
        </Route>

        {/* admin routes (ROLE_ADMIN) */}
        <Route element={<RequireAuth roles={["ROLE_ADMIN"]} />}>
          <Route path="/admin/users" element={<AdminUsersPage />} />
        </Route>

        {/* admin routes visíveis a ADMIN/OPERADOR/VISUALIZADOR */}
        <Route
          element={
            <RequireAuth
              roles={["ROLE_ADMIN", "ROLE_OPERADOR", "ROLE_VISUALIZADOR"]}
            />
          }
        >
          <Route path="/admin/dashboard" element={<AdminDashboardPage />} />
          <Route path="/admin/orders" element={<AdminOrdersPage />} />
          <Route path="/admin/orders/:id" element={<AdminOrderDetailPage />} />
        </Route>
      </Route>
    </Routes>
  );
}