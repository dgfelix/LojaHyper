import type { IUserRegister, IUserLogin, IResponse } from "@/commons/types";
import { api } from "@/lib/axios";

/**
 * Função para cadastrar um novo usuário
 * @param user - Dados do usuário que será cadastrado do tipo IUserRegister
 * @returns - Retorna a resposta da API
 */
const signup = async (user: IUserRegister): Promise<IResponse> => {
  let response = {} as IResponse;
  try {
    const data = await api.post("/users", user);
    response = {
      status: 200,
      success: true,
      message: "Usuário cadastrado com sucesso",
      data: data.data,
    };  
  } catch (err: any) {
    const apiError = err.response?.data;
    // Extrai a primeira mensagem de validationErrors se existir
    const validationErrors: Record<string, string> | undefined = apiError?.validationErrors;
    const firstError = validationErrors
      ? Object.values(validationErrors)[0]
      : undefined;
    response = {
      status: err.response?.status || 400,
      success: false,
      message: firstError || "Usuário não pode ser cadastrado",
      data: apiError,
    };
  }
  return response;
};

/**
 * Função para realizar a autenticação do usuário
 * @param user - Dados do usuário que será autenticado do tipo IUserLogin (username e password)
 * @returns - Retorna a resposta da API
 * Além disso salva o token no localStorage e adiciona o token no cabeçalho da requisição
 */
const login = async (user: IUserLogin) => {
  let response = {} as IResponse;
  try {
    const data = await api.post("/login", user);
    response = {
      status: 200,
      success: true,
      message: "Login bem-sucedido",
      data: data.data,
    };
  } catch (err: any) {
    const status = err?.response?.status ?? 401;
    const apiMessage = err?.response?.data?.message;
    let message = "Usuário ou senha inválidos";
    if (status === 403 && apiMessage) {
      // Conta inativa (RF01) ou acesso negado (RF02).
      message = apiMessage;
    }
    response = {
      status,
      success: false,
      message,
      data: err?.response?.data,
    };
  }
  return response;
};

const AuthService = {
  signup,
  login,
};
export default AuthService;