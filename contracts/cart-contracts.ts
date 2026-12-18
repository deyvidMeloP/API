import { ProductCard, PaymentAmount, InstallmentPlan } from './catalog-contracts';
export interface CartItem { productId: number; quantity: number; }
export type CartLineStatus = 'READY' | 'UNAVAILABLE' | 'NO_PRICE' | 'ZERO_PRICE' | 'OUT_OF_STOCK' | 'UNKNOWN_STOCK' | 'DISABLED' | 'QUANTITY_EXCEEDS_STOCK';
export interface CartLine extends CartItem { status: CartLineStatus; product: ProductCard | null; maxQuantity: number | null; advertisedTotal: PaymentAmount | null; pixTotal: PaymentAmount | null; cardTotal: PaymentAmount | null; }
export interface CartQuote { status: 'EMPTY' | 'COMPLETE' | 'BLOCKED'; items: CartLine[]; totals: { advertised: PaymentAmount; pix: PaymentAmount | null; card: { total: PaymentAmount; plans: InstallmentPlan[] } | null } | null; maxItems: 20; maxQuantity: 99; }
