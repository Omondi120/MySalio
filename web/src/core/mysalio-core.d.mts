type Nullable<T> = T | null | undefined
declare function KtSingleton<T>(): T & (abstract new() => any);
export declare function mysalio(records: any, today: string, months: Array<string>): any;
export declare function monthOf(date: string, startDay: number): string;
export declare function addMonths(ym: string, n: number): string;
export declare function addDays(date: string, n: number): string;
export declare function spoken(said: string, categories: Array<any>, today: string): any;