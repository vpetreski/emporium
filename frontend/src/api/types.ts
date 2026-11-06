export type Money = string;

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export type Role = 'ADMIN' | 'CUSTOMER';

export interface Session {
  authenticated: boolean;
  username: string | null;
  roles: Role[];
}

export type ProductStatus = 'ACTIVE' | 'ARCHIVED';

export interface Product {
  id: string;
  sku: string;
  name: string;
  description: string;
  category: string;
  price: Money;
  currency: string;
  stock: number;
  weightKg: string | null;
  status: ProductStatus;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface ProductInput {
  sku: string;
  name: string;
  description: string;
  category: string;
  price: Money;
  stock: number;
  weightKg: string | null;
}

export interface Category {
  name: string;
  productCount: number;
}

export interface ProductHit {
  id: string;
  sku: string;
  name: string;
  description: string;
  category: string;
  price: Money;
  currency: string;
  stock: number;
  inStock: boolean;
}

export type SortOrder = 'RELEVANCE' | 'PRICE_ASC' | 'PRICE_DESC' | 'NAME' | 'NEWEST';

export interface SearchParams {
  q?: string;
  category?: string;
  minPrice?: string;
  maxPrice?: string;
  inStock?: boolean;
  sort?: SortOrder;
  page?: number;
  size?: number;
}

export interface CartLine {
  productId: string;
  quantity: number;
}

export type Availability = 'AVAILABLE' | 'INSUFFICIENT_STOCK' | 'UNAVAILABLE';

export interface QuoteLine {
  productId: string;
  sku: string | null;
  name: string | null;
  unitPrice: Money | null;
  quantity: number;
  lineTotal: Money | null;
  availableStock: number;
  availability: Availability;
}

export interface Quote {
  lines: QuoteLine[];
  total: Money;
  currency: string;
  purchasable: boolean;
}

export interface CardDetails {
  number: string;
  expiryMonth: number;
  expiryYear: number;
  cvc: string;
  holderName: string;
}

export interface CheckoutRequest {
  lines: CartLine[];
  card: CardDetails;
  expectedTotal: Money;
}

export type OrderStatus = 'PENDING_PAYMENT' | 'PAID' | 'PAYMENT_FAILED';

export interface OrderLine {
  lineNumber: number;
  productId: string;
  sku: string;
  name: string;
  unitPrice: Money;
  quantity: number;
  lineTotal: Money;
}

export interface Order {
  id: string;
  status: OrderStatus;
  lines: OrderLine[];
  itemCount: number;
  total: Money;
  currency: string;
  cardBrand: string;
  cardLastFour: string;
  paymentReference: string | null;
  failureReason: string | null;
  createdAt: string;
  updatedAt: string;
}

export type ImportStatus = 'VALIDATED' | 'APPLIED' | 'REJECTED';
export type RowOutcome = 'CREATE' | 'UPDATE' | 'UNCHANGED' | 'SUPERSEDED' | 'REJECTED' | 'SKIPPED';
export type Severity = 'ERROR' | 'WARNING';

export interface ImportCounts {
  totalRows: number;
  create: number;
  update: number;
  unchanged: number;
  superseded: number;
  rejected: number;
  skipped: number;
  warnings: number;
}

export interface FileIssue {
  severity: Severity;
  code: string;
  message: string;
}

export interface RowIssue {
  severity: Severity;
  code: string;
  column: string | null;
  value: string | null;
  message: string;
}

export interface RowResult {
  line: number;
  sku: string | null;
  name: string | null;
  outcome: RowOutcome;
  issues: RowIssue[];
}

export interface ImportJobOverview {
  id: string;
  fileName: string;
  fileSize: number;
  strict: boolean;
  status: ImportStatus;
  counts: ImportCounts;
  canApply: boolean;
  createdBy: string;
  createdAt: string;
  appliedBy: string | null;
  appliedAt: string | null;
}

export interface ImportJob extends ImportJobOverview {
  sha256: string;
  fileIssues: FileIssue[];
  rows: RowResult[];
}
