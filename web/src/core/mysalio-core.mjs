import {
  fromInt1lka3ktyu79a4 as fromInt,
  subtract16cg4lfi29fq9 as subtract,
  Long2qws0ah9gnpki as Long,
  compare2uud5j30pw5xc as compare,
  divide3tol6kxdi8xn6 as divide,
  multiply18i3gv3wlmcjg as multiply,
  add85si75olwt6n as add,
  protoOf180f3jzyo7rfj as protoOf,
  numberToLong345n6tb1n1i71 as numberToLong,
  convertToIntofdoxh9bstof as convertToInt,
  _Char___init__impl__6a9atx2yltdocdrxs4d as _Char___init__impl__6a9atx,
  padStart36w1507hs626a as padStart,
  substringiqarkczpya5m as substring,
  toInt2q8uldh7sc951 as toInt,
  Unit_instance3vdlo4e4f5ggx as Unit_instance,
  initMetadataForObject1cxne3s9w65el as initMetadataForObject,
  initMetadataForClassbxx6q50dy2s7 as initMetadataForClass,
  VOID3gxj6tk5isa35 as VOID,
  getStringHashCode26igk1bx568vk as getStringHashCode,
  getBooleanHashCode1bbj3u6b3v0a7 as getBooleanHashCode,
  Enum3alwj03lh1n41 as Enum,
  toString30pk9tzaqopn as toString,
  equalsLong28bsrfhwvd686 as equalsLong,
  equals2au1ep9vhcato as equals,
  emptyList1g2z5xcrvp2zy as emptyList,
  toString1pkumu07cwy4m as toString_0,
  hashCodeq5arwsb9dgti as hashCode,
  emptyMapr06gerzljqtm as emptyMap,
  getNumberHashCode2l4nbdcihl25f as getNumberHashCode,
  initMetadataForCompanion1wyw17z38v6ac as initMetadataForCompanion,
  ArrayList_init_$Create$1z3aa4voswqq as ArrayList_init_$Create$,
  toSet2orjxp16sotqu as toSet,
  compareTo3ankvs086tmwq as compareTo,
  toNumberlmbpvqo27r53 as toNumber,
  LinkedHashMap_init_$Create$3aeh9b8t1pf1j as LinkedHashMap_init_$Create$,
  collectionSizeOrDefault36dulx8yinfqm as collectionSizeOrDefault,
  ArrayList_init_$Create$3o344dm0ee4ws as ArrayList_init_$Create$_0,
  Collection1k04j3hzsbod0 as Collection,
  isInterface3d6p8outrmvmk as isInterface,
  checkCountOverflow1ro2fe1r4xvgf as checkCountOverflow,
  HashMap_init_$Create$34xhy9w7sl519 as HashMap_init_$Create$,
  listOf1jh22dvmctj1r as listOf,
  numberToInt1ygmcfwhs2fkq as numberToInt,
  sorted354mfsiv4s7x5 as sorted,
  getValue48kllevslyh6 as getValue,
  addAll1k27qatfgp3k5 as addAll,
  toList383f556t1dixk as toList,
  plus20p0vtfmu0596 as plus,
  distinct10qe1scfdvu5k as distinct,
  coerceIn10f36k81le1mm as coerceIn,
  isNumberiramasdbon0i as isNumber,
  numberToDouble210hrknaofnhf as numberToDouble,
  round2mrvepag8eey0 as round,
  sortedWith2csnbbb21k0lg as sortedWith,
  THROW_CCE2g6jy02ryeudk as THROW_CCE,
  plus310ted5e4i90h as plus_0,
  mapCapacity1h45rc3eh9p2l as mapCapacity,
  coerceAtLeast2bkz8m9ik7hep as coerceAtLeast,
  LinkedHashMap_init_$Create$1gaaqjdgvat9g as LinkedHashMap_init_$Create$_0,
  compareBy2697bq0ffft96 as compareBy,
  copyToArray2j022khrow2yi as copyToArray,
  noWhenBranchMatchedException2a6r7ubxgky5j as noWhenBranchMatchedException,
  FunctionAdapter3lcrrz3moet5b as FunctionAdapter,
  Comparator2b3maoeh98xtg as Comparator,
  compareValues1n2ayl87ihzfk as compareValues,
} from './kotlin-kotlin-stdlib.mjs';
//region block: imports
var imul = Math.imul;
//endregion
//region block: pre-declaration
initMetadataForObject(Dates, 'Dates');
initMetadataForClass(BudgetCalendar, 'BudgetCalendar');
initMetadataForClass(Category, 'Category');
initMetadataForClass(LineType, 'LineType', VOID, Enum);
initMetadataForClass(Line, 'Line');
initMetadataForClass(Extra, 'Extra');
initMetadataForClass(Month, 'Month', Month);
initMetadataForClass(Tx, 'Tx');
initMetadataForClass(GoalMove, 'GoalMove');
initMetadataForClass(Goal, 'Goal');
initMetadataForClass(Budget, 'Budget', Budget);
initMetadataForClass(CategoryLimit, 'CategoryLimit');
initMetadataForCompanion(Companion);
initMetadataForClass(CategoryTone, 'CategoryTone', VOID, Enum);
initMetadataForClass(MonthSummary, 'MonthSummary');
initMetadataForClass(Forecast, 'Forecast');
initMetadataForClass(TooEarly, 'TooEarly', VOID, Forecast);
initMetadataForClass(Ready, 'Ready', VOID, Forecast);
initMetadataForClass(GoalState, 'GoalState', VOID, Enum);
initMetadataForClass(GoalProgress, 'GoalProgress');
initMetadataForClass(MySalioCore, 'MySalioCore');
initMetadataForClass(sam$kotlin_Comparator$0, 'sam$kotlin_Comparator$0', VOID, VOID, [Comparator, FunctionAdapter]);
//endregion
function pad2(n) {
  return n < 10 ? '0' + n : n.toString();
}
function Dates() {
}
protoOf(Dates).u5 = function (y, m, d) {
  var yy = fromInt(m <= 2 ? y - 1 | 0 : y);
  var tmp;
  if (compare(yy, new Long(0, 0)) >= 0) {
    tmp = yy;
  } else {
    // Inline function 'kotlin.Long.minus' call
    tmp = subtract(yy, fromInt(399));
  }
  // Inline function 'kotlin.Long.div' call
  var this_0 = tmp;
  var era = divide(this_0, fromInt(400));
  // Inline function 'kotlin.Long.times' call
  var tmp$ret$2 = multiply(era, fromInt(400));
  var yoe = subtract(yy, tmp$ret$2);
  var mp = (m + 9 | 0) % 12 | 0;
  var doy = (((imul(153, mp) + 2 | 0) / 5 | 0) + d | 0) - 1 | 0;
  // Inline function 'kotlin.Long.times' call
  var tmp_0 = multiply(yoe, fromInt(365));
  // Inline function 'kotlin.Long.div' call
  var tmp$ret$4 = divide(yoe, fromInt(4));
  var tmp_1 = add(tmp_0, tmp$ret$4);
  // Inline function 'kotlin.Long.div' call
  var tmp$ret$5 = divide(yoe, fromInt(100));
  // Inline function 'kotlin.Long.plus' call
  var this_1 = subtract(tmp_1, tmp$ret$5);
  var doe = add(this_1, fromInt(doy));
  // Inline function 'kotlin.Long.times' call
  var tmp$ret$7 = multiply(era, fromInt(146097));
  // Inline function 'kotlin.Long.minus' call
  var this_2 = add(tmp$ret$7, doe);
  return subtract(this_2, fromInt(719468));
};
protoOf(Dates).v5 = function (z0) {
  // Inline function 'kotlin.Long.plus' call
  var z = add(z0, fromInt(719468));
  var tmp;
  if (compare(z, new Long(0, 0)) >= 0) {
    tmp = z;
  } else {
    // Inline function 'kotlin.Long.minus' call
    tmp = subtract(z, fromInt(146096));
  }
  // Inline function 'kotlin.Long.div' call
  var this_0 = tmp;
  var era = divide(this_0, fromInt(146097));
  // Inline function 'kotlin.Long.times' call
  var tmp$ret$3 = multiply(era, fromInt(146097));
  var doe = subtract(z, tmp$ret$3);
  // Inline function 'kotlin.Long.div' call
  var tmp$ret$4 = divide(doe, fromInt(1460));
  var tmp_0 = subtract(doe, tmp$ret$4);
  // Inline function 'kotlin.Long.div' call
  var tmp$ret$5 = divide(doe, fromInt(36524));
  var tmp_1 = add(tmp_0, tmp$ret$5);
  // Inline function 'kotlin.Long.div' call
  var tmp$ret$6 = divide(doe, fromInt(146096));
  // Inline function 'kotlin.Long.div' call
  var this_1 = subtract(tmp_1, tmp$ret$6);
  var yoe = divide(this_1, fromInt(365));
  var tmp_2 = multiply(numberToLong(365), yoe);
  // Inline function 'kotlin.Long.div' call
  var tmp$ret$8 = divide(yoe, fromInt(4));
  var tmp_3 = add(tmp_2, tmp$ret$8);
  // Inline function 'kotlin.Long.div' call
  var tmp$ret$9 = divide(yoe, fromInt(100));
  var doy = subtract(doe, subtract(tmp_3, tmp$ret$9));
  // Inline function 'kotlin.Long.plus' call
  var this_2 = multiply(numberToLong(5), doy);
  // Inline function 'kotlin.Long.div' call
  var this_3 = add(this_2, fromInt(2));
  var mp = divide(this_3, fromInt(153));
  // Inline function 'kotlin.Long.plus' call
  var this_4 = multiply(numberToLong(153), mp);
  // Inline function 'kotlin.Long.div' call
  var this_5 = add(this_4, fromInt(2));
  var tmp$ret$13 = divide(this_5, fromInt(5));
  // Inline function 'kotlin.Long.plus' call
  var this_6 = subtract(doy, tmp$ret$13);
  var tmp$ret$14 = add(this_6, fromInt(1));
  var d = convertToInt(tmp$ret$14);
  var tmp_4;
  if (compare(mp, new Long(10, 0)) < 0) {
    // Inline function 'kotlin.Long.plus' call
    tmp_4 = add(mp, fromInt(3));
  } else {
    // Inline function 'kotlin.Long.minus' call
    tmp_4 = subtract(mp, fromInt(9));
  }
  var m = convertToInt(tmp_4);
  // Inline function 'kotlin.Long.times' call
  var tmp$ret$17 = multiply(era, fromInt(400));
  var tmp0 = add(yoe, tmp$ret$17);
  // Inline function 'kotlin.Long.plus' call
  var other = m <= 2 ? 1 : 0;
  var tmp$ret$18 = add(tmp0, fromInt(other));
  var y = convertToInt(tmp$ret$18);
  return padStart(y.toString(), 4, _Char___init__impl__6a9atx(48)) + '-' + pad2(m) + '-' + pad2(d);
};
protoOf(Dates).w5 = function (ds) {
  return this.u5(toInt(substring(ds, 0, 4)), toInt(substring(ds, 5, 7)), toInt(substring(ds, 8, 10)));
};
protoOf(Dates).x5 = function (ds, n) {
  // Inline function 'kotlin.Long.plus' call
  var this_0 = this.w5(ds);
  var tmp$ret$0 = add(this_0, fromInt(n));
  return this.v5(tmp$ret$0);
};
protoOf(Dates).y5 = function (a, b) {
  return subtract(this.w5(b), this.w5(a));
};
protoOf(Dates).z5 = function (y, m) {
  switch (m) {
    case 2:
      return (y % 4 | 0) === 0 && !((y % 100 | 0) === 0) || (y % 400 | 0) === 0 ? 29 : 28;
    case 4:
    case 6:
    case 9:
    case 11:
      return 30;
    default:
      return 31;
  }
};
protoOf(Dates).a6 = function (ym, n) {
  var y = toInt(substring(ym, 0, 4));
  var m = toInt(substring(ym, 5, 7)) + n | 0;
  while (m > 12) {
    m = m - 12 | 0;
    y = y + 1 | 0;
  }
  while (m < 1) {
    m = m + 12 | 0;
    y = y - 1 | 0;
  }
  return '' + y + '-' + pad2(m);
};
protoOf(Dates).b6 = function (a, b) {
  return imul(toInt(substring(b, 0, 4)) - toInt(substring(a, 0, 4)) | 0, 12) + (toInt(substring(b, 5, 7)) - toInt(substring(a, 5, 7)) | 0) | 0;
};
var Dates_instance;
function Dates_getInstance() {
  return Dates_instance;
}
function BudgetCalendar(startDay) {
  this.c6_1 = (1 <= startDay ? startDay <= 28 : false) ? startDay : 1;
}
protoOf(BudgetCalendar).d6 = function (ym) {
  return this.c6_1 === 1 ? ym + '-01' : this.c6_1 <= 15 ? ym + '-' + pad2(this.c6_1) : Dates_instance.a6(ym, -1) + '-' + pad2(this.c6_1);
};
protoOf(BudgetCalendar).e6 = function (ym) {
  return Dates_instance.x5(this.d6(Dates_instance.a6(ym, 1)), -1);
};
protoOf(BudgetCalendar).f6 = function (ds) {
  var ym = substring(ds, 0, 7);
  if (this.c6_1 === 1)
    return ym;
  var d = toInt(substring(ds, 8, 10));
  return this.c6_1 <= 15 ? d >= this.c6_1 ? ym : Dates_instance.a6(ym, -1) : d >= this.c6_1 ? Dates_instance.a6(ym, 1) : ym;
};
protoOf(BudgetCalendar).g6 = function (ym, ds) {
  // Inline function 'kotlin.Long.plus' call
  var this_0 = Dates_instance.y5(this.d6(ym), ds);
  var tmp$ret$0 = add(this_0, fromInt(1));
  return convertToInt(tmp$ret$0);
};
protoOf(BudgetCalendar).h6 = function (ym, n) {
  return Dates_instance.x5(this.d6(ym), n - 1 | 0);
};
protoOf(BudgetCalendar).i6 = function (ym) {
  return !(this.c6_1 === 1) ? this.g6(ym, this.e6(ym)) : Dates_instance.z5(toInt(substring(ym, 0, 4)), toInt(substring(ym, 5, 7)));
};
function Category(id, carry) {
  carry = carry === VOID ? false : carry;
  this.j6_1 = id;
  this.k6_1 = carry;
}
protoOf(Category).toString = function () {
  return 'Category(id=' + this.j6_1 + ', carry=' + this.k6_1 + ')';
};
protoOf(Category).hashCode = function () {
  var result = getStringHashCode(this.j6_1);
  result = imul(result, 31) + getBooleanHashCode(this.k6_1) | 0;
  return result;
};
protoOf(Category).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof Category))
    return false;
  if (!(this.j6_1 === other.j6_1))
    return false;
  if (!(this.k6_1 === other.k6_1))
    return false;
  return true;
};
var LineType_FIXED_instance;
var LineType_SAVE_instance;
var LineType_SPEND_instance;
var LineType_entriesInitialized;
function LineType_initEntries() {
  if (LineType_entriesInitialized)
    return Unit_instance;
  LineType_entriesInitialized = true;
  LineType_FIXED_instance = new LineType('FIXED', 0);
  LineType_SAVE_instance = new LineType('SAVE', 1);
  LineType_SPEND_instance = new LineType('SPEND', 2);
}
function LineType(name, ordinal) {
  Enum.call(this, name, ordinal);
}
function Line(id, type, amount, catId, isLoan, paid, paidAmt, due, goalId) {
  amount = amount === VOID ? new Long(0, 0) : amount;
  catId = catId === VOID ? null : catId;
  isLoan = isLoan === VOID ? false : isLoan;
  paid = paid === VOID ? false : paid;
  paidAmt = paidAmt === VOID ? null : paidAmt;
  due = due === VOID ? null : due;
  goalId = goalId === VOID ? null : goalId;
  this.l6_1 = id;
  this.m6_1 = type;
  this.n6_1 = amount;
  this.o6_1 = catId;
  this.p6_1 = isLoan;
  this.q6_1 = paid;
  this.r6_1 = paidAmt;
  this.s6_1 = due;
  this.t6_1 = goalId;
}
protoOf(Line).toString = function () {
  return 'Line(id=' + this.l6_1 + ', type=' + this.m6_1.toString() + ', amount=' + this.n6_1.toString() + ', catId=' + this.o6_1 + ', isLoan=' + this.p6_1 + ', paid=' + this.q6_1 + ', paidAmt=' + toString(this.r6_1) + ', due=' + this.s6_1 + ', goalId=' + this.t6_1 + ')';
};
protoOf(Line).hashCode = function () {
  var result = getStringHashCode(this.l6_1);
  result = imul(result, 31) + this.m6_1.hashCode() | 0;
  result = imul(result, 31) + this.n6_1.hashCode() | 0;
  result = imul(result, 31) + (this.o6_1 == null ? 0 : getStringHashCode(this.o6_1)) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.p6_1) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.q6_1) | 0;
  result = imul(result, 31) + (this.r6_1 == null ? 0 : this.r6_1.hashCode()) | 0;
  result = imul(result, 31) + (this.s6_1 == null ? 0 : this.s6_1) | 0;
  result = imul(result, 31) + (this.t6_1 == null ? 0 : getStringHashCode(this.t6_1)) | 0;
  return result;
};
protoOf(Line).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof Line))
    return false;
  if (!(this.l6_1 === other.l6_1))
    return false;
  if (!this.m6_1.equals(other.m6_1))
    return false;
  if (!equalsLong(this.n6_1, other.n6_1))
    return false;
  if (!(this.o6_1 == other.o6_1))
    return false;
  if (!(this.p6_1 === other.p6_1))
    return false;
  if (!(this.q6_1 === other.q6_1))
    return false;
  if (!equals(this.r6_1, other.r6_1))
    return false;
  if (!(this.s6_1 == other.s6_1))
    return false;
  if (!(this.t6_1 == other.t6_1))
    return false;
  return true;
};
function Extra(amount, date) {
  this.u6_1 = amount;
  this.v6_1 = date;
}
protoOf(Extra).toString = function () {
  return 'Extra(amount=' + this.u6_1.toString() + ', date=' + this.v6_1 + ')';
};
protoOf(Extra).hashCode = function () {
  var result = this.u6_1.hashCode();
  result = imul(result, 31) + getStringHashCode(this.v6_1) | 0;
  return result;
};
protoOf(Extra).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof Extra))
    return false;
  if (!equalsLong(this.u6_1, other.u6_1))
    return false;
  if (!(this.v6_1 === other.v6_1))
    return false;
  return true;
};
function Month(income, extra, lines) {
  income = income === VOID ? new Long(0, 0) : income;
  extra = extra === VOID ? emptyList() : extra;
  lines = lines === VOID ? emptyList() : lines;
  this.w6_1 = income;
  this.x6_1 = extra;
  this.y6_1 = lines;
}
protoOf(Month).toString = function () {
  return 'Month(income=' + this.w6_1.toString() + ', extra=' + toString_0(this.x6_1) + ', lines=' + toString_0(this.y6_1) + ')';
};
protoOf(Month).hashCode = function () {
  var result = this.w6_1.hashCode();
  result = imul(result, 31) + hashCode(this.x6_1) | 0;
  result = imul(result, 31) + hashCode(this.y6_1) | 0;
  return result;
};
protoOf(Month).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof Month))
    return false;
  if (!equalsLong(this.w6_1, other.w6_1))
    return false;
  if (!equals(this.x6_1, other.x6_1))
    return false;
  if (!equals(this.y6_1, other.y6_1))
    return false;
  return true;
};
function Tx(id, date, amount, catId) {
  this.z6_1 = id;
  this.a7_1 = date;
  this.b7_1 = amount;
  this.c7_1 = catId;
}
protoOf(Tx).toString = function () {
  return 'Tx(id=' + this.z6_1 + ', date=' + this.a7_1 + ', amount=' + this.b7_1.toString() + ', catId=' + this.c7_1 + ')';
};
protoOf(Tx).hashCode = function () {
  var result = getStringHashCode(this.z6_1);
  result = imul(result, 31) + getStringHashCode(this.a7_1) | 0;
  result = imul(result, 31) + this.b7_1.hashCode() | 0;
  result = imul(result, 31) + getStringHashCode(this.c7_1) | 0;
  return result;
};
protoOf(Tx).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof Tx))
    return false;
  if (!(this.z6_1 === other.z6_1))
    return false;
  if (!(this.a7_1 === other.a7_1))
    return false;
  if (!equalsLong(this.b7_1, other.b7_1))
    return false;
  if (!(this.c7_1 === other.c7_1))
    return false;
  return true;
};
function GoalMove(amount) {
  this.d7_1 = amount;
}
protoOf(GoalMove).toString = function () {
  return 'GoalMove(amount=' + this.d7_1.toString() + ')';
};
protoOf(GoalMove).hashCode = function () {
  return this.d7_1.hashCode();
};
protoOf(GoalMove).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GoalMove))
    return false;
  if (!equalsLong(this.d7_1, other.d7_1))
    return false;
  return true;
};
function Goal(id, target, start, by, moves) {
  start = start === VOID ? new Long(0, 0) : start;
  by = by === VOID ? null : by;
  moves = moves === VOID ? emptyList() : moves;
  this.e7_1 = id;
  this.f7_1 = target;
  this.g7_1 = start;
  this.h7_1 = by;
  this.i7_1 = moves;
}
protoOf(Goal).toString = function () {
  return 'Goal(id=' + this.e7_1 + ', target=' + this.f7_1.toString() + ', start=' + this.g7_1.toString() + ', by=' + this.h7_1 + ', moves=' + toString_0(this.i7_1) + ')';
};
protoOf(Goal).hashCode = function () {
  var result = getStringHashCode(this.e7_1);
  result = imul(result, 31) + this.f7_1.hashCode() | 0;
  result = imul(result, 31) + this.g7_1.hashCode() | 0;
  result = imul(result, 31) + (this.h7_1 == null ? 0 : getStringHashCode(this.h7_1)) | 0;
  result = imul(result, 31) + hashCode(this.i7_1) | 0;
  return result;
};
protoOf(Goal).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof Goal))
    return false;
  if (!(this.e7_1 === other.e7_1))
    return false;
  if (!equalsLong(this.f7_1, other.f7_1))
    return false;
  if (!equalsLong(this.g7_1, other.g7_1))
    return false;
  if (!(this.h7_1 == other.h7_1))
    return false;
  if (!equals(this.i7_1, other.i7_1))
    return false;
  return true;
};
function Budget(cats, months, tx, goals, startDay) {
  cats = cats === VOID ? emptyList() : cats;
  months = months === VOID ? emptyMap() : months;
  tx = tx === VOID ? emptyList() : tx;
  goals = goals === VOID ? emptyList() : goals;
  startDay = startDay === VOID ? 1 : startDay;
  this.j7_1 = cats;
  this.k7_1 = months;
  this.l7_1 = tx;
  this.m7_1 = goals;
  this.n7_1 = startDay;
}
protoOf(Budget).toString = function () {
  return 'Budget(cats=' + toString_0(this.j7_1) + ', months=' + toString_0(this.k7_1) + ', tx=' + toString_0(this.l7_1) + ', goals=' + toString_0(this.m7_1) + ', startDay=' + this.n7_1 + ')';
};
protoOf(Budget).hashCode = function () {
  var result = hashCode(this.j7_1);
  result = imul(result, 31) + hashCode(this.k7_1) | 0;
  result = imul(result, 31) + hashCode(this.l7_1) | 0;
  result = imul(result, 31) + hashCode(this.m7_1) | 0;
  result = imul(result, 31) + this.n7_1 | 0;
  return result;
};
protoOf(Budget).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof Budget))
    return false;
  if (!equals(this.j7_1, other.j7_1))
    return false;
  if (!equals(this.k7_1, other.k7_1))
    return false;
  if (!equals(this.l7_1, other.l7_1))
    return false;
  if (!equals(this.m7_1, other.m7_1))
    return false;
  if (!(this.n7_1 === other.n7_1))
    return false;
  return true;
};
function billCost(_this__u8e3s4) {
  var tmp;
  if (_this__u8e3s4.q6_1) {
    var tmp0_elvis_lhs = _this__u8e3s4.r6_1;
    tmp = tmp0_elvis_lhs == null ? _this__u8e3s4.n6_1 : tmp0_elvis_lhs;
  } else {
    var tmp0 = _this__u8e3s4.n6_1;
    var tmp1_elvis_lhs = _this__u8e3s4.r6_1;
    // Inline function 'kotlin.comparisons.maxOf' call
    var b = tmp1_elvis_lhs == null ? new Long(0, 0) : tmp1_elvis_lhs;
    tmp = compare(tmp0, b) >= 0 ? tmp0 : b;
  }
  return tmp;
}
function billPaidSoFar(_this__u8e3s4) {
  var tmp;
  if (_this__u8e3s4.q6_1) {
    tmp = billCost(_this__u8e3s4);
  } else {
    var tmp0_elvis_lhs = _this__u8e3s4.r6_1;
    tmp = tmp0_elvis_lhs == null ? new Long(0, 0) : tmp0_elvis_lhs;
  }
  return tmp;
}
function LineType_FIXED_getInstance() {
  LineType_initEntries();
  return LineType_FIXED_instance;
}
function LineType_SAVE_getInstance() {
  LineType_initEntries();
  return LineType_SAVE_instance;
}
function LineType_SPEND_getInstance() {
  LineType_initEntries();
  return LineType_SPEND_instance;
}
function CategoryLimit(lineId, catId, spent, limit, planned, carried, left, pct) {
  this.o7_1 = lineId;
  this.p7_1 = catId;
  this.q7_1 = spent;
  this.r7_1 = limit;
  this.s7_1 = planned;
  this.t7_1 = carried;
  this.u7_1 = left;
  this.v7_1 = pct;
}
protoOf(CategoryLimit).w7 = function () {
  return Companion_instance.x7(this.v7_1);
};
protoOf(CategoryLimit).toString = function () {
  return 'CategoryLimit(lineId=' + this.o7_1 + ', catId=' + this.p7_1 + ', spent=' + this.q7_1.toString() + ', limit=' + this.r7_1.toString() + ', planned=' + this.s7_1.toString() + ', carried=' + this.t7_1.toString() + ', left=' + this.u7_1.toString() + ', pct=' + this.v7_1 + ')';
};
protoOf(CategoryLimit).hashCode = function () {
  var result = getStringHashCode(this.o7_1);
  result = imul(result, 31) + getStringHashCode(this.p7_1) | 0;
  result = imul(result, 31) + this.q7_1.hashCode() | 0;
  result = imul(result, 31) + this.r7_1.hashCode() | 0;
  result = imul(result, 31) + this.s7_1.hashCode() | 0;
  result = imul(result, 31) + this.t7_1.hashCode() | 0;
  result = imul(result, 31) + this.u7_1.hashCode() | 0;
  result = imul(result, 31) + getNumberHashCode(this.v7_1) | 0;
  return result;
};
protoOf(CategoryLimit).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof CategoryLimit))
    return false;
  if (!(this.o7_1 === other.o7_1))
    return false;
  if (!(this.p7_1 === other.p7_1))
    return false;
  if (!equalsLong(this.q7_1, other.q7_1))
    return false;
  if (!equalsLong(this.r7_1, other.r7_1))
    return false;
  if (!equalsLong(this.s7_1, other.s7_1))
    return false;
  if (!equalsLong(this.t7_1, other.t7_1))
    return false;
  if (!equalsLong(this.u7_1, other.u7_1))
    return false;
  if (!equals(this.v7_1, other.v7_1))
    return false;
  return true;
};
var CategoryTone_OK_instance;
var CategoryTone_AMBER_instance;
var CategoryTone_LIMIT_REACHED_instance;
var CategoryTone_OVER_instance;
function Companion() {
}
protoOf(Companion).x7 = function (pct) {
  return pct > 100 ? CategoryTone_OVER_getInstance() : pct >= 100 ? CategoryTone_LIMIT_REACHED_getInstance() : pct >= 80 ? CategoryTone_AMBER_getInstance() : CategoryTone_OK_getInstance();
};
var Companion_instance;
function Companion_getInstance() {
  return Companion_instance;
}
var CategoryTone_entriesInitialized;
function CategoryTone_initEntries() {
  if (CategoryTone_entriesInitialized)
    return Unit_instance;
  CategoryTone_entriesInitialized = true;
  CategoryTone_OK_instance = new CategoryTone('OK', 0);
  CategoryTone_AMBER_instance = new CategoryTone('AMBER', 1);
  CategoryTone_LIMIT_REACHED_instance = new CategoryTone('LIMIT_REACHED', 2);
  CategoryTone_OVER_instance = new CategoryTone('OVER', 3);
}
function CategoryTone(name, ordinal) {
  Enum.call(this, name, ordinal);
}
function MonthSummary(ym, hasPlan, income, extra, fixedTotal, paidFixed, unpaidFixed, loanTotal, unpaidLoans, billsTotal, unpaidBills, unpaidCount, saveTotal, limitTotal, tx, spent, unplanned, spendable, unallocated, daysLeft, spentToday, dailyGuide, safeToday, byCat, cats, budgeted) {
  this.y7_1 = ym;
  this.z7_1 = hasPlan;
  this.a8_1 = income;
  this.b8_1 = extra;
  this.c8_1 = fixedTotal;
  this.d8_1 = paidFixed;
  this.e8_1 = unpaidFixed;
  this.f8_1 = loanTotal;
  this.g8_1 = unpaidLoans;
  this.h8_1 = billsTotal;
  this.i8_1 = unpaidBills;
  this.j8_1 = unpaidCount;
  this.k8_1 = saveTotal;
  this.l8_1 = limitTotal;
  this.m8_1 = tx;
  this.n8_1 = spent;
  this.o8_1 = unplanned;
  this.p8_1 = spendable;
  this.q8_1 = unallocated;
  this.r8_1 = daysLeft;
  this.s8_1 = spentToday;
  this.t8_1 = dailyGuide;
  this.u8_1 = safeToday;
  this.v8_1 = byCat;
  this.w8_1 = cats;
  this.x8_1 = budgeted;
}
protoOf(MonthSummary).y8 = function (t) {
  return this.z7_1 && !this.x8_1.p(t.c7_1);
};
protoOf(MonthSummary).toString = function () {
  return 'MonthSummary(ym=' + this.y7_1 + ', hasPlan=' + this.z7_1 + ', income=' + this.a8_1.toString() + ', extra=' + this.b8_1.toString() + ', fixedTotal=' + this.c8_1.toString() + ', paidFixed=' + this.d8_1.toString() + ', unpaidFixed=' + this.e8_1.toString() + ', loanTotal=' + this.f8_1.toString() + ', unpaidLoans=' + this.g8_1.toString() + ', billsTotal=' + this.h8_1.toString() + ', unpaidBills=' + this.i8_1.toString() + ', unpaidCount=' + this.j8_1 + ', saveTotal=' + this.k8_1.toString() + ', limitTotal=' + this.l8_1.toString() + ', tx=' + toString_0(this.m8_1) + ', spent=' + this.n8_1.toString() + ', unplanned=' + this.o8_1.toString() + ', spendable=' + this.p8_1.toString() + ', unallocated=' + this.q8_1.toString() + ', daysLeft=' + this.r8_1 + ', spentToday=' + this.s8_1.toString() + ', dailyGuide=' + this.t8_1 + ', safeToday=' + this.u8_1 + ', byCat=' + toString_0(this.v8_1) + ', cats=' + toString_0(this.w8_1) + ', budgeted=' + toString_0(this.x8_1) + ')';
};
protoOf(MonthSummary).hashCode = function () {
  var result = getStringHashCode(this.y7_1);
  result = imul(result, 31) + getBooleanHashCode(this.z7_1) | 0;
  result = imul(result, 31) + this.a8_1.hashCode() | 0;
  result = imul(result, 31) + this.b8_1.hashCode() | 0;
  result = imul(result, 31) + this.c8_1.hashCode() | 0;
  result = imul(result, 31) + this.d8_1.hashCode() | 0;
  result = imul(result, 31) + this.e8_1.hashCode() | 0;
  result = imul(result, 31) + this.f8_1.hashCode() | 0;
  result = imul(result, 31) + this.g8_1.hashCode() | 0;
  result = imul(result, 31) + this.h8_1.hashCode() | 0;
  result = imul(result, 31) + this.i8_1.hashCode() | 0;
  result = imul(result, 31) + this.j8_1 | 0;
  result = imul(result, 31) + this.k8_1.hashCode() | 0;
  result = imul(result, 31) + this.l8_1.hashCode() | 0;
  result = imul(result, 31) + hashCode(this.m8_1) | 0;
  result = imul(result, 31) + this.n8_1.hashCode() | 0;
  result = imul(result, 31) + this.o8_1.hashCode() | 0;
  result = imul(result, 31) + this.p8_1.hashCode() | 0;
  result = imul(result, 31) + this.q8_1.hashCode() | 0;
  result = imul(result, 31) + this.r8_1 | 0;
  result = imul(result, 31) + this.s8_1.hashCode() | 0;
  result = imul(result, 31) + getNumberHashCode(this.t8_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.u8_1) | 0;
  result = imul(result, 31) + hashCode(this.v8_1) | 0;
  result = imul(result, 31) + hashCode(this.w8_1) | 0;
  result = imul(result, 31) + hashCode(this.x8_1) | 0;
  return result;
};
protoOf(MonthSummary).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof MonthSummary))
    return false;
  if (!(this.y7_1 === other.y7_1))
    return false;
  if (!(this.z7_1 === other.z7_1))
    return false;
  if (!equalsLong(this.a8_1, other.a8_1))
    return false;
  if (!equalsLong(this.b8_1, other.b8_1))
    return false;
  if (!equalsLong(this.c8_1, other.c8_1))
    return false;
  if (!equalsLong(this.d8_1, other.d8_1))
    return false;
  if (!equalsLong(this.e8_1, other.e8_1))
    return false;
  if (!equalsLong(this.f8_1, other.f8_1))
    return false;
  if (!equalsLong(this.g8_1, other.g8_1))
    return false;
  if (!equalsLong(this.h8_1, other.h8_1))
    return false;
  if (!equalsLong(this.i8_1, other.i8_1))
    return false;
  if (!(this.j8_1 === other.j8_1))
    return false;
  if (!equalsLong(this.k8_1, other.k8_1))
    return false;
  if (!equalsLong(this.l8_1, other.l8_1))
    return false;
  if (!equals(this.m8_1, other.m8_1))
    return false;
  if (!equalsLong(this.n8_1, other.n8_1))
    return false;
  if (!equalsLong(this.o8_1, other.o8_1))
    return false;
  if (!equalsLong(this.p8_1, other.p8_1))
    return false;
  if (!equalsLong(this.q8_1, other.q8_1))
    return false;
  if (!(this.r8_1 === other.r8_1))
    return false;
  if (!equalsLong(this.s8_1, other.s8_1))
    return false;
  if (!equals(this.t8_1, other.t8_1))
    return false;
  if (!equals(this.u8_1, other.u8_1))
    return false;
  if (!equals(this.v8_1, other.v8_1))
    return false;
  if (!equals(this.w8_1, other.w8_1))
    return false;
  if (!equals(this.x8_1, other.x8_1))
    return false;
  return true;
};
function TooEarly(payday, needDays) {
  Forecast.call(this);
  this.z8_1 = payday;
  this.a9_1 = needDays;
}
protoOf(TooEarly).toString = function () {
  return 'TooEarly(payday=' + this.z8_1 + ', needDays=' + this.a9_1 + ')';
};
protoOf(TooEarly).hashCode = function () {
  var result = getStringHashCode(this.z8_1);
  result = imul(result, 31) + this.a9_1 | 0;
  return result;
};
protoOf(TooEarly).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof TooEarly))
    return false;
  if (!(this.z8_1 === other.z8_1))
    return false;
  if (!(this.a9_1 === other.a9_1))
    return false;
  return true;
};
function Ready(pace, payday, lastDay, end, guide, ok, over, runOut, daysShort) {
  Forecast.call(this);
  this.b9_1 = pace;
  this.c9_1 = payday;
  this.d9_1 = lastDay;
  this.e9_1 = end;
  this.f9_1 = guide;
  this.g9_1 = ok;
  this.h9_1 = over;
  this.i9_1 = runOut;
  this.j9_1 = daysShort;
}
protoOf(Ready).toString = function () {
  return 'Ready(pace=' + this.b9_1 + ', payday=' + this.c9_1 + ', lastDay=' + this.d9_1 + ', end=' + this.e9_1 + ', guide=' + this.f9_1 + ', ok=' + this.g9_1 + ', over=' + this.h9_1 + ', runOut=' + this.i9_1 + ', daysShort=' + this.j9_1 + ')';
};
protoOf(Ready).hashCode = function () {
  var result = getNumberHashCode(this.b9_1);
  result = imul(result, 31) + getStringHashCode(this.c9_1) | 0;
  result = imul(result, 31) + getStringHashCode(this.d9_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.e9_1) | 0;
  result = imul(result, 31) + getNumberHashCode(this.f9_1) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.g9_1) | 0;
  result = imul(result, 31) + getBooleanHashCode(this.h9_1) | 0;
  result = imul(result, 31) + (this.i9_1 == null ? 0 : getStringHashCode(this.i9_1)) | 0;
  result = imul(result, 31) + (this.j9_1 == null ? 0 : this.j9_1) | 0;
  return result;
};
protoOf(Ready).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof Ready))
    return false;
  if (!equals(this.b9_1, other.b9_1))
    return false;
  if (!(this.c9_1 === other.c9_1))
    return false;
  if (!(this.d9_1 === other.d9_1))
    return false;
  if (!equals(this.e9_1, other.e9_1))
    return false;
  if (!equals(this.f9_1, other.f9_1))
    return false;
  if (!(this.g9_1 === other.g9_1))
    return false;
  if (!(this.h9_1 === other.h9_1))
    return false;
  if (!(this.i9_1 == other.i9_1))
    return false;
  if (!(this.j9_1 == other.j9_1))
    return false;
  return true;
};
function Forecast() {
}
var GoalState_REACHED_instance;
var GoalState_SHORT_instance;
var GoalState_ON_TRACK_instance;
var GoalState_BEHIND_instance;
var GoalState_ETA_instance;
var GoalState_NOTHING_instance;
var GoalState_entriesInitialized;
function GoalState_initEntries() {
  if (GoalState_entriesInitialized)
    return Unit_instance;
  GoalState_entriesInitialized = true;
  GoalState_REACHED_instance = new GoalState('REACHED', 0);
  GoalState_SHORT_instance = new GoalState('SHORT', 1);
  GoalState_ON_TRACK_instance = new GoalState('ON_TRACK', 2);
  GoalState_BEHIND_instance = new GoalState('BEHIND', 3);
  GoalState_ETA_instance = new GoalState('ETA', 4);
  GoalState_NOTHING_instance = new GoalState('NOTHING', 5);
}
function GoalState(name, ordinal) {
  Enum.call(this, name, ordinal);
}
function GoalProgress(saved, left, pct, monthly, monthsLeft, need, eta, state) {
  this.k9_1 = saved;
  this.l9_1 = left;
  this.m9_1 = pct;
  this.n9_1 = monthly;
  this.o9_1 = monthsLeft;
  this.p9_1 = need;
  this.q9_1 = eta;
  this.r9_1 = state;
}
protoOf(GoalProgress).toString = function () {
  return 'GoalProgress(saved=' + this.k9_1.toString() + ', left=' + this.l9_1.toString() + ', pct=' + this.m9_1 + ', monthly=' + this.n9_1.toString() + ', monthsLeft=' + this.o9_1 + ', need=' + this.p9_1.toString() + ', eta=' + this.q9_1 + ', state=' + this.r9_1.toString() + ')';
};
protoOf(GoalProgress).hashCode = function () {
  var result = this.k9_1.hashCode();
  result = imul(result, 31) + this.l9_1.hashCode() | 0;
  result = imul(result, 31) + getNumberHashCode(this.m9_1) | 0;
  result = imul(result, 31) + this.n9_1.hashCode() | 0;
  result = imul(result, 31) + (this.o9_1 == null ? 0 : this.o9_1) | 0;
  result = imul(result, 31) + this.p9_1.hashCode() | 0;
  result = imul(result, 31) + (this.q9_1 == null ? 0 : getStringHashCode(this.q9_1)) | 0;
  result = imul(result, 31) + this.r9_1.hashCode() | 0;
  return result;
};
protoOf(GoalProgress).equals = function (other) {
  if (this === other)
    return true;
  if (!(other instanceof GoalProgress))
    return false;
  if (!equalsLong(this.k9_1, other.k9_1))
    return false;
  if (!equalsLong(this.l9_1, other.l9_1))
    return false;
  if (!equals(this.m9_1, other.m9_1))
    return false;
  if (!equalsLong(this.n9_1, other.n9_1))
    return false;
  if (!(this.o9_1 == other.o9_1))
    return false;
  if (!equalsLong(this.p9_1, other.p9_1))
    return false;
  if (!(this.q9_1 == other.q9_1))
    return false;
  if (!this.r9_1.equals(other.r9_1))
    return false;
  return true;
};
function compute($this, ym) {
  var m = $this.s9_1.k7_1.u(ym);
  var tmp1_elvis_lhs = m == null ? null : m.y6_1;
  var lines = tmp1_elvis_lhs == null ? emptyList() : tmp1_elvis_lhs;
  // Inline function 'kotlin.collections.filter' call
  // Inline function 'kotlin.collections.filterTo' call
  var destination = ArrayList_init_$Create$();
  var _iterator__ex2g4s = lines.f();
  while (_iterator__ex2g4s.g()) {
    var element = _iterator__ex2g4s.h();
    if (element.m6_1.equals(LineType_FIXED_getInstance())) {
      destination.d(element);
    }
  }
  var fixed = destination;
  // Inline function 'kotlin.collections.filter' call
  // Inline function 'kotlin.collections.filterTo' call
  var destination_0 = ArrayList_init_$Create$();
  var _iterator__ex2g4s_0 = lines.f();
  while (_iterator__ex2g4s_0.g()) {
    var element_0 = _iterator__ex2g4s_0.h();
    if (element_0.m6_1.equals(LineType_SAVE_getInstance())) {
      destination_0.d(element_0);
    }
  }
  var saves = destination_0;
  // Inline function 'kotlin.collections.filter' call
  // Inline function 'kotlin.collections.filterTo' call
  var destination_1 = ArrayList_init_$Create$();
  var _iterator__ex2g4s_1 = lines.f();
  while (_iterator__ex2g4s_1.g()) {
    var element_1 = _iterator__ex2g4s_1.h();
    if (element_1.m6_1.equals(LineType_SPEND_getInstance())) {
      destination_1.d(element_1);
    }
  }
  var spends = destination_1;
  var tmp3_safe_receiver = m == null ? null : m.x6_1;
  var tmp;
  if (tmp3_safe_receiver == null) {
    tmp = null;
  } else {
    // Inline function 'kotlin.collections.sumOf' call
    var sum = new Long(0, 0);
    var _iterator__ex2g4s_2 = tmp3_safe_receiver.f();
    while (_iterator__ex2g4s_2.g()) {
      var element_2 = _iterator__ex2g4s_2.h();
      var tmp_0 = sum;
      var tmp$ret$10 = element_2.u6_1;
      sum = add(tmp_0, tmp$ret$10);
    }
    tmp = sum;
  }
  var tmp4_elvis_lhs = tmp;
  var extra = tmp4_elvis_lhs == null ? new Long(0, 0) : tmp4_elvis_lhs;
  var tmp6_elvis_lhs = m == null ? null : m.w6_1;
  var income = add(tmp6_elvis_lhs == null ? new Long(0, 0) : tmp6_elvis_lhs, extra);
  // Inline function 'kotlin.collections.sumOf' call
  var sum_0 = new Long(0, 0);
  var _iterator__ex2g4s_3 = fixed.f();
  while (_iterator__ex2g4s_3.g()) {
    var element_3 = _iterator__ex2g4s_3.h();
    var tmp_1 = sum_0;
    var tmp$ret$12 = billCost(element_3);
    sum_0 = add(tmp_1, tmp$ret$12);
  }
  var fixedTotal = sum_0;
  // Inline function 'kotlin.collections.sumOf' call
  var sum_1 = new Long(0, 0);
  var _iterator__ex2g4s_4 = fixed.f();
  while (_iterator__ex2g4s_4.g()) {
    var element_4 = _iterator__ex2g4s_4.h();
    var tmp_2 = sum_1;
    var tmp$ret$14 = billPaidSoFar(element_4);
    sum_1 = add(tmp_2, tmp$ret$14);
  }
  var paidFixed = sum_1;
  var unpaidFixed = subtract(fixedTotal, paidFixed);
  // Inline function 'kotlin.collections.filter' call
  // Inline function 'kotlin.collections.filterTo' call
  var destination_2 = ArrayList_init_$Create$();
  var _iterator__ex2g4s_5 = fixed.f();
  while (_iterator__ex2g4s_5.g()) {
    var element_5 = _iterator__ex2g4s_5.h();
    if (element_5.p6_1) {
      destination_2.d(element_5);
    }
  }
  var loans = destination_2;
  // Inline function 'kotlin.collections.sumOf' call
  var sum_2 = new Long(0, 0);
  var _iterator__ex2g4s_6 = loans.f();
  while (_iterator__ex2g4s_6.g()) {
    var element_6 = _iterator__ex2g4s_6.h();
    var tmp_3 = sum_2;
    var tmp$ret$19 = billCost(element_6);
    sum_2 = add(tmp_3, tmp$ret$19);
  }
  var loanTotal = sum_2;
  // Inline function 'kotlin.collections.sumOf' call
  var sum_3 = new Long(0, 0);
  var _iterator__ex2g4s_7 = loans.f();
  while (_iterator__ex2g4s_7.g()) {
    var element_7 = _iterator__ex2g4s_7.h();
    var tmp_4 = sum_3;
    var tmp$ret$21 = billPaidSoFar(element_7);
    sum_3 = add(tmp_4, tmp$ret$21);
  }
  var tmp$ret$20 = sum_3;
  var unpaidLoans = subtract(loanTotal, tmp$ret$20);
  // Inline function 'kotlin.collections.sumOf' call
  var sum_4 = new Long(0, 0);
  var _iterator__ex2g4s_8 = saves.f();
  while (_iterator__ex2g4s_8.g()) {
    var element_8 = _iterator__ex2g4s_8.h();
    var tmp_5 = sum_4;
    var tmp$ret$23 = element_8.n6_1;
    sum_4 = add(tmp_5, tmp$ret$23);
  }
  var saveTotal = sum_4;
  // Inline function 'kotlin.collections.sumOf' call
  var sum_5 = new Long(0, 0);
  var _iterator__ex2g4s_9 = spends.f();
  while (_iterator__ex2g4s_9.g()) {
    var element_9 = _iterator__ex2g4s_9.h();
    var tmp_6 = sum_5;
    var tmp$ret$25 = element_9.n6_1;
    sum_5 = add(tmp_6, tmp$ret$25);
  }
  var limitTotal = sum_5;
  // Inline function 'kotlin.collections.filter' call
  var tmp0 = $this.s9_1.l7_1;
  // Inline function 'kotlin.collections.filterTo' call
  var destination_3 = ArrayList_init_$Create$();
  var _iterator__ex2g4s_10 = tmp0.f();
  while (_iterator__ex2g4s_10.g()) {
    var element_10 = _iterator__ex2g4s_10.h();
    if ($this.u9_1.f6(element_10.a7_1) === ym) {
      destination_3.d(element_10);
    }
  }
  var tx = destination_3;
  // Inline function 'kotlin.collections.sumOf' call
  var sum_6 = new Long(0, 0);
  var _iterator__ex2g4s_11 = tx.f();
  while (_iterator__ex2g4s_11.g()) {
    var element_11 = _iterator__ex2g4s_11.h();
    var tmp_7 = sum_6;
    var tmp$ret$30 = element_11.b7_1;
    sum_6 = add(tmp_7, tmp$ret$30);
  }
  var spent = sum_6;
  // Inline function 'kotlin.collections.mapNotNull' call
  // Inline function 'kotlin.collections.mapNotNullTo' call
  var destination_4 = ArrayList_init_$Create$();
  // Inline function 'kotlin.collections.forEach' call
  var _iterator__ex2g4s_12 = spends.f();
  while (_iterator__ex2g4s_12.g()) {
    var element_12 = _iterator__ex2g4s_12.h();
    var tmp0_safe_receiver = element_12.o6_1;
    if (tmp0_safe_receiver == null)
      null;
    else {
      // Inline function 'kotlin.let' call
      destination_4.d(tmp0_safe_receiver);
    }
  }
  var budgeted = toSet(destination_4);
  var tmp_8;
  if (m == null) {
    tmp_8 = new Long(0, 0);
  } else {
    // Inline function 'kotlin.collections.filter' call
    // Inline function 'kotlin.collections.filterTo' call
    var destination_5 = ArrayList_init_$Create$();
    var _iterator__ex2g4s_13 = tx.f();
    while (_iterator__ex2g4s_13.g()) {
      var element_13 = _iterator__ex2g4s_13.h();
      if (!budgeted.p(element_13.c7_1)) {
        destination_5.d(element_13);
      }
    }
    // Inline function 'kotlin.collections.sumOf' call
    var sum_7 = new Long(0, 0);
    var _iterator__ex2g4s_14 = destination_5.f();
    while (_iterator__ex2g4s_14.g()) {
      var element_14 = _iterator__ex2g4s_14.h();
      var tmp_9 = sum_7;
      var tmp$ret$42 = element_14.b7_1;
      sum_7 = add(tmp_9, tmp$ret$42);
    }
    tmp_8 = sum_7;
  }
  var unplanned = tmp_8;
  var spendable = subtract(subtract(subtract(subtract(income, paidFixed), unpaidFixed), saveTotal), spent);
  var unallocated = subtract(subtract(subtract(income, fixedTotal), saveTotal), limitTotal);
  var days = $this.u9_1.i6(ym);
  var daysLeft = ym === $this.v9_1 ? (days - $this.u9_1.g6(ym, $this.t9_1) | 0) + 1 | 0 : compareTo(ym, $this.v9_1) > 0 ? days : 0;
  var tmp_10;
  if (ym === $this.v9_1) {
    // Inline function 'kotlin.collections.filter' call
    // Inline function 'kotlin.collections.filterTo' call
    var destination_6 = ArrayList_init_$Create$();
    var _iterator__ex2g4s_15 = tx.f();
    while (_iterator__ex2g4s_15.g()) {
      var element_15 = _iterator__ex2g4s_15.h();
      if (element_15.a7_1 === $this.t9_1) {
        destination_6.d(element_15);
      }
    }
    // Inline function 'kotlin.collections.sumOf' call
    var sum_8 = new Long(0, 0);
    var _iterator__ex2g4s_16 = destination_6.f();
    while (_iterator__ex2g4s_16.g()) {
      var element_16 = _iterator__ex2g4s_16.h();
      var tmp_11 = sum_8;
      var tmp$ret$47 = element_16.b7_1;
      sum_8 = add(tmp_11, tmp$ret$47);
    }
    tmp_10 = sum_8;
  } else {
    tmp_10 = new Long(0, 0);
  }
  var spentToday = tmp_10;
  var tmp_12;
  if (daysLeft > 0) {
    var tmp0_0 = new Long(0, 0);
    // Inline function 'kotlin.math.max' call
    var b = add(spendable, spentToday);
    var tmp$ret$48 = compare(tmp0_0, b) >= 0 ? tmp0_0 : b;
    tmp_12 = toNumber(tmp$ret$48) / daysLeft;
  } else {
    tmp_12 = 0.0;
  }
  var dailyGuide = tmp_12;
  var safeToday = dailyGuide - toNumber(spentToday);
  var byCat = LinkedHashMap_init_$Create$();
  // Inline function 'kotlin.collections.forEach' call
  var _iterator__ex2g4s_17 = tx.f();
  while (_iterator__ex2g4s_17.g()) {
    var element_17 = _iterator__ex2g4s_17.h();
    var tmp2 = element_17.c7_1;
    var tmp0_elvis_lhs = byCat.u(element_17.c7_1);
    // Inline function 'kotlin.collections.set' call
    var value = add(tmp0_elvis_lhs == null ? new Long(0, 0) : tmp0_elvis_lhs, element_17.b7_1);
    byCat.z1(tmp2, value);
  }
  // Inline function 'kotlin.collections.map' call
  // Inline function 'kotlin.collections.mapTo' call
  var destination_7 = ArrayList_init_$Create$_0(collectionSizeOrDefault(spends, 10));
  var _iterator__ex2g4s_18 = spends.f();
  while (_iterator__ex2g4s_18.g()) {
    var item = _iterator__ex2g4s_18.h();
    var tmp0_elvis_lhs_0 = item.o6_1;
    var catId = tmp0_elvis_lhs_0 == null ? '' : tmp0_elvis_lhs_0;
    var tmp1_elvis_lhs_0 = byCat.u(catId);
    var s = tmp1_elvis_lhs_0 == null ? new Long(0, 0) : tmp1_elvis_lhs_0;
    var carried = $this.y9(ym, catId);
    var limit = add(item.n6_1, carried);
    var pct = compare(limit, new Long(0, 0)) > 0 ? toNumber(s) / toNumber(limit) * 100 : compare(s, new Long(0, 0)) > 0 ? 101.0 : 0.0;
    var tmp$ret$54 = new CategoryLimit(item.l6_1, catId, s, limit, item.n6_1, carried, subtract(limit, s), pct);
    destination_7.d(tmp$ret$54);
  }
  var cats = destination_7;
  var tmp_13 = !(m == null);
  var tmp_14 = subtract(fixedTotal, loanTotal);
  var tmp_15 = subtract(unpaidFixed, unpaidLoans);
  var tmp$ret$55;
  $l$block: {
    // Inline function 'kotlin.collections.count' call
    var tmp_16;
    if (isInterface(fixed, Collection)) {
      tmp_16 = fixed.o();
    } else {
      tmp_16 = false;
    }
    if (tmp_16) {
      tmp$ret$55 = 0;
      break $l$block;
    }
    var count = 0;
    var _iterator__ex2g4s_19 = fixed.f();
    while (_iterator__ex2g4s_19.g()) {
      var element_18 = _iterator__ex2g4s_19.h();
      if (!element_18.q6_1) {
        count = count + 1 | 0;
        checkCountOverflow(count);
      }
    }
    tmp$ret$55 = count;
  }
  return new MonthSummary(ym, tmp_13, income, extra, fixedTotal, paidFixed, unpaidFixed, loanTotal, unpaidLoans, tmp_14, tmp_15, tmp$ret$55, saveTotal, limitTotal, tx, spent, unplanned, spendable, unallocated, daysLeft, spentToday, dailyGuide, safeToday, byCat, cats, budgeted);
}
function MySalioCore(budget, today) {
  this.s9_1 = budget;
  this.t9_1 = today;
  this.u9_1 = new BudgetCalendar(this.s9_1.n7_1);
  this.v9_1 = this.u9_1.f6(this.t9_1);
  this.w9_1 = HashMap_init_$Create$();
  this.x9_1 = HashMap_init_$Create$();
}
protoOf(MySalioCore).z9 = function (ym) {
  var tmp0_elvis_lhs = this.w9_1.u(ym);
  var tmp;
  if (tmp0_elvis_lhs == null) {
    // Inline function 'kotlin.also' call
    var this_0 = compute(this, ym);
    // Inline function 'kotlin.collections.set' call
    this.w9_1.z1(ym, this_0);
    tmp = this_0;
  } else {
    tmp = tmp0_elvis_lhs;
  }
  return tmp;
};
protoOf(MySalioCore).y9 = function (ym, catId) {
  var tmp0 = this.s9_1.j7_1;
  var tmp$ret$0;
  $l$block: {
    // Inline function 'kotlin.collections.firstOrNull' call
    var _iterator__ex2g4s = tmp0.f();
    while (_iterator__ex2g4s.g()) {
      var element = _iterator__ex2g4s.h();
      if (element.j6_1 === catId) {
        tmp$ret$0 = element;
        break $l$block;
      }
    }
    tmp$ret$0 = null;
  }
  var cat = tmp$ret$0;
  if (cat == null || !cat.k6_1)
    return new Long(0, 0);
  var prev = Dates_instance.a6(ym, -1);
  var tmp0_elvis_lhs = this.s9_1.k7_1.u(prev);
  var tmp;
  if (tmp0_elvis_lhs == null) {
    return new Long(0, 0);
  } else {
    tmp = tmp0_elvis_lhs;
  }
  var pm = tmp;
  var tmp0_0 = pm.y6_1;
  var tmp$ret$2;
  $l$block_1: {
    // Inline function 'kotlin.collections.none' call
    var tmp_0;
    if (isInterface(tmp0_0, Collection)) {
      tmp_0 = tmp0_0.o();
    } else {
      tmp_0 = false;
    }
    if (tmp_0) {
      tmp$ret$2 = true;
      break $l$block_1;
    }
    var _iterator__ex2g4s_0 = tmp0_0.f();
    while (_iterator__ex2g4s_0.g()) {
      var element_0 = _iterator__ex2g4s_0.h();
      if (element_0.m6_1.equals(LineType_SPEND_getInstance()) && element_0.o6_1 === catId) {
        tmp$ret$2 = false;
        break $l$block_1;
      }
    }
    tmp$ret$2 = true;
  }
  if (tmp$ret$2)
    return new Long(0, 0);
  var key = prev + '|' + catId;
  var tmp1_safe_receiver = this.x9_1.u(key);
  if (tmp1_safe_receiver == null)
    null;
  else {
    // Inline function 'kotlin.let' call
    return tmp1_safe_receiver;
  }
  var tmp0_1 = this.x9_1;
  // Inline function 'kotlin.collections.set' call
  var value = new Long(0, 0);
  tmp0_1.z1(key, value);
  var tmp0_2 = this.z9(prev).w8_1;
  var tmp$ret$7;
  $l$block_2: {
    // Inline function 'kotlin.collections.firstOrNull' call
    var _iterator__ex2g4s_1 = tmp0_2.f();
    while (_iterator__ex2g4s_1.g()) {
      var element_1 = _iterator__ex2g4s_1.h();
      if (element_1.p7_1 === catId) {
        tmp$ret$7 = element_1;
        break $l$block_2;
      }
    }
    tmp$ret$7 = null;
  }
  var x = tmp$ret$7;
  var tmp_1;
  if (!(x == null)) {
    var tmp0_3 = new Long(0, 0);
    // Inline function 'kotlin.math.max' call
    var b = x.u7_1;
    tmp_1 = compare(tmp0_3, b) >= 0 ? tmp0_3 : b;
  } else {
    tmp_1 = new Long(0, 0);
  }
  var v = tmp_1;
  // Inline function 'kotlin.collections.set' call
  this.x9_1.z1(key, v);
  return v;
};
protoOf(MySalioCore).aa = function (ym) {
  var c = this.z9(ym);
  var out = LinkedHashMap_init_$Create$();
  if (!c.z7_1)
    return out;
  var days = this.u9_1.i6(ym);
  var pool = subtract(subtract(c.a8_1, c.c8_1), c.k8_1);
  var byDay = HashMap_init_$Create$();
  // Inline function 'kotlin.collections.forEach' call
  var _iterator__ex2g4s = c.m8_1.f();
  while (_iterator__ex2g4s.g()) {
    var element = _iterator__ex2g4s.h();
    var tmp2 = element.a7_1;
    var tmp0_elvis_lhs = byDay.u(element.a7_1);
    // Inline function 'kotlin.collections.set' call
    var value = add(tmp0_elvis_lhs == null ? new Long(0, 0) : tmp0_elvis_lhs, element.b7_1);
    byDay.z1(tmp2, value);
  }
  var before = new Long(0, 0);
  var inductionVariable = 1;
  if (inductionVariable <= days)
    do {
      var d = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      var ds = this.u9_1.h6(ym, d);
      var tmp0 = new Long(0, 0);
      // Inline function 'kotlin.math.max' call
      var b = subtract(pool, before);
      var tmp$ret$3 = compare(tmp0, b) >= 0 ? tmp0 : b;
      // Inline function 'kotlin.collections.set' call
      var value_0 = toNumber(tmp$ret$3) / ((days - d | 0) + 1 | 0);
      out.z1(ds, value_0);
      var tmp = before;
      var tmp0_elvis_lhs_0 = byDay.u(ds);
      before = add(tmp, tmp0_elvis_lhs_0 == null ? new Long(0, 0) : tmp0_elvis_lhs_0);
    }
     while (!(d === days));
  return out;
};
protoOf(MySalioCore).ba = function (line, ym) {
  var tmp0_elvis_lhs = line.s6_1;
  var tmp;
  if (tmp0_elvis_lhs == null) {
    return null;
  } else {
    tmp = tmp0_elvis_lhs;
  }
  var due = tmp;
  if (due === 0)
    return null;
  var s = this.u9_1.d6(ym);
  var e = this.u9_1.e6(ym);
  var b0 = substring(s, 0, 7);
  var _iterator__ex2g4s = listOf([b0, Dates_instance.a6(b0, 1)]).f();
  while (_iterator__ex2g4s.g()) {
    var b = _iterator__ex2g4s.h();
    var y = toInt(substring(b, 0, 4));
    var mo = toInt(substring(b, 5, 7));
    // Inline function 'kotlin.math.min' call
    var b_0 = Dates_instance.z5(y, mo);
    var tmp$ret$0 = Math.min(due, b_0);
    var ds = b + '-' + pad2(tmp$ret$0);
    if (compareTo(ds, s) >= 0 && compareTo(ds, e) <= 0)
      return ds;
  }
  return null;
};
protoOf(MySalioCore).ca = function () {
  var ym = this.v9_1;
  var c = this.z9(ym);
  if (!c.z7_1 || compare(c.a8_1, new Long(0, 0)) <= 0)
    return null;
  var past = this.u9_1.g6(ym, this.t9_1) - 1 | 0;
  var payday = this.u9_1.d6(Dates_instance.a6(ym, 1));
  var lastDay = Dates_instance.x5(payday, -1);
  if (past < 3)
    return new TooEarly(payday, 3 - past | 0);
  // Inline function 'kotlin.math.max' call
  var b = toNumber(subtract(c.n8_1, c.s8_1)) / past;
  var pace = Math.max(0.0, b);
  // Inline function 'kotlin.math.max' call
  var b_0 = pace - toNumber(c.s8_1);
  var todayRest = Math.max(0.0, b_0);
  // Inline function 'kotlin.Long.minus' call
  var this_0 = c.p8_1;
  var afterToday = toNumber(this_0) - todayRest;
  // Inline function 'kotlin.math.max' call
  var b_1 = c.r8_1 - 1 | 0;
  var rest = Math.max(0, b_1);
  var end = afterToday - pace * rest;
  var ok = end >= 0;
  var runOut = null;
  var short = null;
  if (!ok) {
    var tmp;
    if (afterToday <= 0 || pace === 0.0) {
      tmp = 0;
    } else {
      // Inline function 'kotlin.math.floor' call
      var x = afterToday / pace;
      var tmp$ret$4 = Math.floor(x);
      tmp = numberToInt(tmp$ret$4);
    }
    var days = tmp;
    runOut = Dates_instance.x5(this.t9_1, afterToday <= 0 ? 0 : days + 1 | 0);
    // Inline function 'kotlin.math.max' call
    var b_2 = convertToInt(Dates_instance.y5(runOut, payday));
    short = Math.max(1, b_2);
  }
  return new Ready(pace, payday, lastDay, end, c.t8_1, ok, compare(c.p8_1, new Long(0, 0)) < 0, runOut, short);
};
protoOf(MySalioCore).da = function (g) {
  var cur = this.v9_1;
  // Inline function 'kotlin.collections.filter' call
  var tmp0 = sorted(this.s9_1.k7_1.v());
  // Inline function 'kotlin.collections.filterTo' call
  var destination = ArrayList_init_$Create$();
  var _iterator__ex2g4s = tmp0.f();
  while (_iterator__ex2g4s.g()) {
    var element = _iterator__ex2g4s.h();
    if (compareTo(element, cur) <= 0) {
      destination.d(element);
    }
  }
  // Inline function 'kotlin.collections.flatMap' call
  // Inline function 'kotlin.collections.flatMapTo' call
  var destination_0 = ArrayList_init_$Create$();
  var _iterator__ex2g4s_0 = destination.f();
  while (_iterator__ex2g4s_0.g()) {
    var element_0 = _iterator__ex2g4s_0.h();
    var list = getValue(this.s9_1.k7_1, element_0).y6_1;
    addAll(destination_0, list);
  }
  // Inline function 'kotlin.collections.filter' call
  // Inline function 'kotlin.collections.filterTo' call
  var destination_1 = ArrayList_init_$Create$();
  var _iterator__ex2g4s_1 = destination_0.f();
  while (_iterator__ex2g4s_1.g()) {
    var element_1 = _iterator__ex2g4s_1.h();
    if (element_1.m6_1.equals(LineType_SAVE_getInstance()) && element_1.t6_1 === g.e7_1 && !equalsLong(element_1.n6_1, new Long(0, 0))) {
      destination_1.d(element_1);
    }
  }
  // Inline function 'kotlin.collections.sumOf' call
  var sum = new Long(0, 0);
  var _iterator__ex2g4s_2 = destination_1.f();
  while (_iterator__ex2g4s_2.g()) {
    var element_2 = _iterator__ex2g4s_2.h();
    var tmp = sum;
    var tmp$ret$10 = element_2.n6_1;
    sum = add(tmp, tmp$ret$10);
  }
  var fromLines = sum;
  // Inline function 'kotlin.collections.sumOf' call
  var this_0 = g.i7_1;
  var sum_0 = new Long(0, 0);
  var _iterator__ex2g4s_3 = this_0.f();
  while (_iterator__ex2g4s_3.g()) {
    var element_3 = _iterator__ex2g4s_3.h();
    var tmp_0 = sum_0;
    var tmp$ret$12 = element_3.d7_1;
    sum_0 = add(tmp_0, tmp$ret$12);
  }
  var fromMoves = sum_0;
  var tmp0_0 = new Long(0, 0);
  // Inline function 'kotlin.math.max' call
  var b = add(add(g.g7_1, fromLines), fromMoves);
  var saved = compare(tmp0_0, b) >= 0 ? tmp0_0 : b;
  var tmp0_1 = new Long(0, 0);
  // Inline function 'kotlin.math.max' call
  var b_0 = subtract(g.f7_1, saved);
  var left = compare(tmp0_1, b_0) >= 0 ? tmp0_1 : b_0;
  var tmp_1;
  if (!equalsLong(g.f7_1, new Long(0, 0))) {
    // Inline function 'kotlin.math.min' call
    var b_1 = toNumber(saved) / toNumber(g.f7_1) * 100;
    tmp_1 = Math.min(100.0, b_1);
  } else {
    tmp_1 = 0.0;
  }
  var pct = tmp_1;
  var tmp0_safe_receiver = this.s9_1.k7_1.u(cur);
  var tmp1_elvis_lhs = tmp0_safe_receiver == null ? null : tmp0_safe_receiver.y6_1;
  // Inline function 'kotlin.collections.filter' call
  var tmp0_2 = tmp1_elvis_lhs == null ? emptyList() : tmp1_elvis_lhs;
  // Inline function 'kotlin.collections.filterTo' call
  var destination_2 = ArrayList_init_$Create$();
  var _iterator__ex2g4s_4 = tmp0_2.f();
  while (_iterator__ex2g4s_4.g()) {
    var element_4 = _iterator__ex2g4s_4.h();
    if (element_4.m6_1.equals(LineType_SAVE_getInstance()) && element_4.t6_1 === g.e7_1) {
      destination_2.d(element_4);
    }
  }
  // Inline function 'kotlin.collections.sumOf' call
  var sum_1 = new Long(0, 0);
  var _iterator__ex2g4s_5 = destination_2.f();
  while (_iterator__ex2g4s_5.g()) {
    var element_5 = _iterator__ex2g4s_5.h();
    var tmp_2 = sum_1;
    var tmp$ret$20 = element_5.n6_1;
    sum_1 = add(tmp_2, tmp$ret$20);
  }
  var monthly = sum_1;
  var tmp2_safe_receiver = g.h7_1;
  var tmp_3;
  if (tmp2_safe_receiver == null) {
    tmp_3 = null;
  } else {
    // Inline function 'kotlin.let' call
    // Inline function 'kotlin.math.max' call
    var b_2 = Dates_instance.b6(cur, tmp2_safe_receiver);
    tmp_3 = Math.max(0, b_2);
  }
  var monthsLeft = tmp_3;
  var tmp_4;
  if (!equalsLong(left, new Long(0, 0)) && !(monthsLeft == null) && !(monthsLeft === 0)) {
    // Inline function 'kotlin.math.ceil' call
    var x = toNumber(left) / monthsLeft;
    var tmp$ret$24 = Math.ceil(x);
    tmp_4 = numberToLong(tmp$ret$24);
  } else {
    tmp_4 = new Long(0, 0);
  }
  var need = tmp_4;
  var tmp_5;
  if (!equalsLong(left, new Long(0, 0)) && !equalsLong(monthly, new Long(0, 0))) {
    var tmp_6 = Dates_instance;
    // Inline function 'kotlin.math.ceil' call
    var x_0 = toNumber(left) / toNumber(monthly);
    var tmp$ret$25 = Math.ceil(x_0);
    tmp_5 = tmp_6.a6(cur, numberToInt(tmp$ret$25));
  } else {
    tmp_5 = null;
  }
  var eta = tmp_5;
  var tmp_7;
  if (!equalsLong(g.f7_1, new Long(0, 0)) && equalsLong(left, new Long(0, 0))) {
    tmp_7 = GoalState_REACHED_getInstance();
  } else {
    if (!(g.h7_1 == null) && monthsLeft === 0) {
      tmp_7 = GoalState_SHORT_getInstance();
    } else {
      var tmp_8;
      if (!(g.h7_1 == null)) {
        var tmp_9 = toNumber(monthly);
        // Inline function 'kotlin.Long.minus' call
        tmp_8 = tmp_9 >= toNumber(need) - 0.5;
      } else {
        tmp_8 = false;
      }
      if (tmp_8) {
        tmp_7 = GoalState_ON_TRACK_getInstance();
      } else {
        if (!(g.h7_1 == null)) {
          tmp_7 = GoalState_BEHIND_getInstance();
        } else {
          if (!(eta == null)) {
            tmp_7 = GoalState_ETA_getInstance();
          } else {
            tmp_7 = GoalState_NOTHING_getInstance();
          }
        }
      }
    }
  }
  var state = tmp_7;
  return new GoalProgress(saved, left, pct, monthly, monthsLeft, need, eta, state);
};
function CategoryTone_OK_getInstance() {
  CategoryTone_initEntries();
  return CategoryTone_OK_instance;
}
function CategoryTone_AMBER_getInstance() {
  CategoryTone_initEntries();
  return CategoryTone_AMBER_instance;
}
function CategoryTone_LIMIT_REACHED_getInstance() {
  CategoryTone_initEntries();
  return CategoryTone_LIMIT_REACHED_instance;
}
function CategoryTone_OVER_getInstance() {
  CategoryTone_initEntries();
  return CategoryTone_OVER_instance;
}
function GoalState_REACHED_getInstance() {
  GoalState_initEntries();
  return GoalState_REACHED_instance;
}
function GoalState_SHORT_getInstance() {
  GoalState_initEntries();
  return GoalState_SHORT_instance;
}
function GoalState_ON_TRACK_getInstance() {
  GoalState_initEntries();
  return GoalState_ON_TRACK_instance;
}
function GoalState_BEHIND_getInstance() {
  GoalState_initEntries();
  return GoalState_BEHIND_instance;
}
function GoalState_ETA_getInstance() {
  GoalState_initEntries();
  return GoalState_ETA_instance;
}
function GoalState_NOTHING_getInstance() {
  GoalState_initEntries();
  return GoalState_NOTHING_instance;
}
function mysalio(records, today, months) {
  var budget = budgetOf(records);
  var core = new MySalioCore(budget, today);
  var o = obj();
  o.today = today;
  o.startDay = budget.n7_1;
  o.currentMonth = core.v9_1;
  var ms = obj();
  var _iterator__ex2g4s = distinct(plus(toList(months), core.v9_1)).f();
  while (_iterator__ex2g4s.g()) {
    var ym = _iterator__ex2g4s.h();
    ms[ym] = monthJs(core, ym);
  }
  o.months = ms;
  o.forecast = forecastJs(core.ca());
  var goals = obj();
  var _iterator__ex2g4s_0 = budget.m7_1.f();
  while (_iterator__ex2g4s_0.g()) {
    var g = _iterator__ex2g4s_0.h();
    var p = core.da(g);
    var x = obj();
    x.saved = toNumber(p.k9_1);
    x.left = toNumber(p.l9_1);
    x.pct = p.m9_1;
    x.monthly = toNumber(p.n9_1);
    x.monthsLeft = p.o9_1;
    x.need = toNumber(p.p9_1);
    x.eta = p.q9_1;
    x.state = p.r9_1.x_1;
    goals[g.e7_1] = x;
  }
  o.goals = goals;
  return o;
}
function monthOf(date, startDay) {
  return (new BudgetCalendar(coerceIn(startDay, 1, 28))).f6(date);
}
function addMonths(ym, n) {
  return Dates_instance.a6(ym, n);
}
function addDays(date, n) {
  return Dates_instance.x5(date, n);
}
function list(d) {
  var tmp;
  if (d == null || d == undefined) {
    tmp = emptyList();
  } else {
    // Inline function 'kotlin.js.unsafeCast' call
    tmp = toList(d);
  }
  return tmp;
}
function str(r, k) {
  var tmp = r[k];
  return (!(tmp == null) ? typeof tmp === 'string' : false) ? tmp : null;
}
function lng(r, k) {
  var tmp = r[k];
  var tmp0_safe_receiver = isNumber(tmp) ? tmp : null;
  var tmp1_safe_receiver = tmp0_safe_receiver == null ? null : numberToDouble(tmp0_safe_receiver);
  var tmp_0;
  if (tmp1_safe_receiver == null) {
    tmp_0 = null;
  } else {
    // Inline function 'kotlin.let' call
    tmp_0 = numberToLong(round(tmp1_safe_receiver));
  }
  return tmp_0;
}
function bool(r, k) {
  return r[k] == true;
}
function obj() {
  return {};
}
function lineType(s) {
  switch (s) {
    case 'fixed':
      return LineType_FIXED_getInstance();
    case 'save':
      return LineType_SAVE_getInstance();
    case 'spend':
      return LineType_SPEND_getInstance();
    default:
      return null;
  }
}
function budgetOf(records) {
  var position = budgetOf$lambda;
  // Inline function 'kotlin.collections.sortedBy' call
  var this_0 = list(records.categories);
  // Inline function 'kotlin.comparisons.compareBy' call
  var tmp = budgetOf$lambda_0(position);
  var tmp$ret$1 = new sam$kotlin_Comparator$0(tmp);
  // Inline function 'kotlin.collections.map' call
  var this_1 = sortedWith(this_0, tmp$ret$1);
  // Inline function 'kotlin.collections.mapTo' call
  var destination = ArrayList_init_$Create$_0(collectionSizeOrDefault(this_1, 10));
  var _iterator__ex2g4s = this_1.f();
  while (_iterator__ex2g4s.g()) {
    var item = _iterator__ex2g4s.h();
    var tmp_0 = item.id;
    var tmp$ret$4 = new Category((!(tmp_0 == null) ? typeof tmp_0 === 'string' : false) ? tmp_0 : THROW_CCE(), bool(item, 'carry'));
    destination.d(tmp$ret$4);
  }
  var cats = destination;
  var monthRecs = list(records.months);
  var lineRecs = list(records.budget_lines);
  var extraRecs = list(records.extra_incomes);
  // Inline function 'kotlin.collections.map' call
  // Inline function 'kotlin.collections.mapTo' call
  var destination_0 = ArrayList_init_$Create$_0(collectionSizeOrDefault(monthRecs, 10));
  var _iterator__ex2g4s_0 = monthRecs.f();
  while (_iterator__ex2g4s_0.g()) {
    var item_0 = _iterator__ex2g4s_0.h();
    var tmp_1 = item_0.id;
    var tmp$ret$7 = (!(tmp_1 == null) ? typeof tmp_1 === 'string' : false) ? tmp_1 : THROW_CCE();
    destination_0.d(tmp$ret$7);
  }
  var tmp_2 = destination_0;
  // Inline function 'kotlin.collections.mapNotNull' call
  // Inline function 'kotlin.collections.mapNotNullTo' call
  var destination_1 = ArrayList_init_$Create$();
  // Inline function 'kotlin.collections.forEach' call
  var _iterator__ex2g4s_1 = lineRecs.f();
  while (_iterator__ex2g4s_1.g()) {
    var element = _iterator__ex2g4s_1.h();
    var tmp0_safe_receiver = str(element, 'ym');
    if (tmp0_safe_receiver == null)
      null;
    else {
      // Inline function 'kotlin.let' call
      destination_1.d(tmp0_safe_receiver);
    }
  }
  var tmp_3 = plus_0(tmp_2, destination_1);
  // Inline function 'kotlin.collections.mapNotNull' call
  // Inline function 'kotlin.collections.mapNotNullTo' call
  var destination_2 = ArrayList_init_$Create$();
  // Inline function 'kotlin.collections.forEach' call
  var _iterator__ex2g4s_2 = extraRecs.f();
  while (_iterator__ex2g4s_2.g()) {
    var element_0 = _iterator__ex2g4s_2.h();
    var tmp0_safe_receiver_0 = str(element_0, 'ym');
    if (tmp0_safe_receiver_0 == null)
      null;
    else {
      // Inline function 'kotlin.let' call
      destination_2.d(tmp0_safe_receiver_0);
    }
  }
  var yms = sorted(distinct(plus_0(tmp_3, destination_2)));
  // Inline function 'kotlin.collections.associateWith' call
  var result = LinkedHashMap_init_$Create$_0(coerceAtLeast(mapCapacity(collectionSizeOrDefault(yms, 10)), 16));
  // Inline function 'kotlin.collections.associateWithTo' call
  var _iterator__ex2g4s_3 = yms.f();
  while (_iterator__ex2g4s_3.g()) {
    var element_1 = _iterator__ex2g4s_3.h();
    var tmp$ret$25;
    $l$block: {
      // Inline function 'kotlin.collections.firstOrNull' call
      var _iterator__ex2g4s_4 = monthRecs.f();
      while (_iterator__ex2g4s_4.g()) {
        var element_2 = _iterator__ex2g4s_4.h();
        if (element_2.id == element_1) {
          tmp$ret$25 = element_2;
          break $l$block;
        }
      }
      tmp$ret$25 = null;
    }
    var monthRec = tmp$ret$25;
    var tmp0_elvis_lhs = monthRec == null ? null : lng(monthRec, 'income');
    var tmp_4 = tmp0_elvis_lhs == null ? new Long(0, 0) : tmp0_elvis_lhs;
    // Inline function 'kotlin.collections.filter' call
    // Inline function 'kotlin.collections.filterTo' call
    var destination_3 = ArrayList_init_$Create$();
    var _iterator__ex2g4s_5 = extraRecs.f();
    while (_iterator__ex2g4s_5.g()) {
      var element_3 = _iterator__ex2g4s_5.h();
      if (str(element_3, 'ym') === element_1) {
        destination_3.d(element_3);
      }
    }
    // Inline function 'kotlin.collections.map' call
    // Inline function 'kotlin.collections.mapTo' call
    var destination_4 = ArrayList_init_$Create$_0(collectionSizeOrDefault(destination_3, 10));
    var _iterator__ex2g4s_6 = destination_3.f();
    while (_iterator__ex2g4s_6.g()) {
      var item_1 = _iterator__ex2g4s_6.h();
      var tmp0_elvis_lhs_0 = lng(item_1, 'amount');
      var tmp_5 = tmp0_elvis_lhs_0 == null ? new Long(0, 0) : tmp0_elvis_lhs_0;
      var tmp1_elvis_lhs = str(item_1, 'date');
      var tmp$ret$32 = new Extra(tmp_5, tmp1_elvis_lhs == null ? element_1 + '-01' : tmp1_elvis_lhs);
      destination_4.d(tmp$ret$32);
    }
    var tmp_6 = destination_4;
    // Inline function 'kotlin.collections.filter' call
    // Inline function 'kotlin.collections.filterTo' call
    var destination_5 = ArrayList_init_$Create$();
    var _iterator__ex2g4s_7 = lineRecs.f();
    while (_iterator__ex2g4s_7.g()) {
      var element_4 = _iterator__ex2g4s_7.h();
      if (str(element_4, 'ym') === element_1) {
        destination_5.d(element_4);
      }
    }
    var tmp_7 = destination_5;
    var tmp_8 = budgetOf$lambda_1(position);
    // Inline function 'kotlin.collections.mapNotNull' call
    var tmp0 = sortedWith(tmp_7, compareBy([tmp_8, budgetOf$lambda_2]));
    // Inline function 'kotlin.collections.mapNotNullTo' call
    var destination_6 = ArrayList_init_$Create$();
    // Inline function 'kotlin.collections.forEach' call
    var _iterator__ex2g4s_8 = tmp0.f();
    while (_iterator__ex2g4s_8.g()) {
      var element_5 = _iterator__ex2g4s_8.h();
      var tmp$ret$40;
      $l$block_0: {
        var tmp0_elvis_lhs_1 = lineType(str(element_5, 'type'));
        var tmp_9;
        if (tmp0_elvis_lhs_1 == null) {
          tmp$ret$40 = null;
          break $l$block_0;
        } else {
          tmp_9 = tmp0_elvis_lhs_1;
        }
        var type = tmp_9;
        var tmp_10 = element_5.id;
        var tmp_11 = (!(tmp_10 == null) ? typeof tmp_10 === 'string' : false) ? tmp_10 : THROW_CCE();
        var tmp1_elvis_lhs_0 = lng(element_5, 'amount');
        var tmp_12 = tmp1_elvis_lhs_0 == null ? new Long(0, 0) : tmp1_elvis_lhs_0;
        var tmp_13 = str(element_5, 'cat_id');
        var tmp_14 = str(element_5, 'kind') === 'loan';
        var tmp_15 = bool(element_5, 'paid');
        var tmp_16 = lng(element_5, 'paid_amt');
        var tmp2_safe_receiver = lng(element_5, 'due');
        tmp$ret$40 = new Line(tmp_11, type, tmp_12, tmp_13, tmp_14, tmp_15, tmp_16, tmp2_safe_receiver == null ? null : convertToInt(tmp2_safe_receiver), str(element_5, 'goal_id'));
      }
      var tmp0_safe_receiver_1 = tmp$ret$40;
      if (tmp0_safe_receiver_1 == null)
        null;
      else {
        // Inline function 'kotlin.let' call
        destination_6.d(tmp0_safe_receiver_1);
      }
    }
    var tmp$ret$24 = new Month(tmp_4, tmp_6, destination_6);
    result.z1(element_1, tmp$ret$24);
  }
  var months = result;
  // Inline function 'kotlin.collections.mapNotNull' call
  var tmp0_0 = list(records.transactions);
  // Inline function 'kotlin.collections.mapNotNullTo' call
  var destination_7 = ArrayList_init_$Create$();
  // Inline function 'kotlin.collections.forEach' call
  var _iterator__ex2g4s_9 = tmp0_0.f();
  while (_iterator__ex2g4s_9.g()) {
    var element_6 = _iterator__ex2g4s_9.h();
    var tmp$ret$47;
    $l$block_1: {
      var tmp0_elvis_lhs_2 = str(element_6, 'date');
      var tmp_17;
      if (tmp0_elvis_lhs_2 == null) {
        tmp$ret$47 = null;
        break $l$block_1;
      } else {
        tmp_17 = tmp0_elvis_lhs_2;
      }
      var date = tmp_17;
      var tmp_18 = element_6.id;
      var tmp_19 = (!(tmp_18 == null) ? typeof tmp_18 === 'string' : false) ? tmp_18 : THROW_CCE();
      var tmp1_elvis_lhs_1 = lng(element_6, 'amount');
      var tmp_20 = tmp1_elvis_lhs_1 == null ? new Long(0, 0) : tmp1_elvis_lhs_1;
      var tmp2_elvis_lhs = str(element_6, 'cat_id');
      tmp$ret$47 = new Tx(tmp_19, date, tmp_20, tmp2_elvis_lhs == null ? 'other' : tmp2_elvis_lhs);
    }
    var tmp0_safe_receiver_2 = tmp$ret$47;
    if (tmp0_safe_receiver_2 == null)
      null;
    else {
      // Inline function 'kotlin.let' call
      destination_7.d(tmp0_safe_receiver_2);
    }
  }
  var tmp_21 = destination_7;
  var tmp_22 = budgetOf$lambda_3;
  var tx = sortedWith(tmp_21, compareBy([tmp_22, budgetOf$lambda_4]));
  // Inline function 'kotlin.collections.groupBy' call
  var tmp0_1 = list(records.goal_moves);
  // Inline function 'kotlin.collections.groupByTo' call
  var destination_8 = LinkedHashMap_init_$Create$();
  var _iterator__ex2g4s_10 = tmp0_1.f();
  while (_iterator__ex2g4s_10.g()) {
    var element_7 = _iterator__ex2g4s_10.h();
    var key = str(element_7, 'goal_id');
    // Inline function 'kotlin.collections.getOrPut' call
    var value = destination_8.u(key);
    var tmp_23;
    if (value == null) {
      var answer = ArrayList_init_$Create$();
      destination_8.z1(key, answer);
      tmp_23 = answer;
    } else {
      tmp_23 = value;
    }
    var list_0 = tmp_23;
    list_0.d(element_7);
  }
  var moves = destination_8;
  // Inline function 'kotlin.collections.map' call
  var this_2 = list(records.goals);
  // Inline function 'kotlin.collections.mapTo' call
  var destination_9 = ArrayList_init_$Create$_0(collectionSizeOrDefault(this_2, 10));
  var _iterator__ex2g4s_11 = this_2.f();
  while (_iterator__ex2g4s_11.g()) {
    var item_2 = _iterator__ex2g4s_11.h();
    var tmp_24 = item_2.id;
    var tmp_25 = (!(tmp_24 == null) ? typeof tmp_24 === 'string' : false) ? tmp_24 : THROW_CCE();
    var tmp0_elvis_lhs_3 = lng(item_2, 'target');
    var tmp_26 = tmp0_elvis_lhs_3 == null ? new Long(0, 0) : tmp0_elvis_lhs_3;
    var tmp1_elvis_lhs_2 = lng(item_2, 'start');
    var tmp_27 = tmp1_elvis_lhs_2 == null ? new Long(0, 0) : tmp1_elvis_lhs_2;
    var tmp_28 = str(item_2, 'by_ym');
    var tmp_29 = item_2.id;
    // Inline function 'kotlin.collections.orEmpty' call
    var tmp0_elvis_lhs_4 = moves.u((!(tmp_29 == null) ? typeof tmp_29 === 'string' : false) ? tmp_29 : THROW_CCE());
    // Inline function 'kotlin.collections.map' call
    var this_3 = tmp0_elvis_lhs_4 == null ? emptyList() : tmp0_elvis_lhs_4;
    // Inline function 'kotlin.collections.mapTo' call
    var destination_10 = ArrayList_init_$Create$_0(collectionSizeOrDefault(this_3, 10));
    var _iterator__ex2g4s_12 = this_3.f();
    while (_iterator__ex2g4s_12.g()) {
      var item_3 = _iterator__ex2g4s_12.h();
      var tmp0_elvis_lhs_5 = lng(item_3, 'amount');
      var tmp$ret$61 = new GoalMove(tmp0_elvis_lhs_5 == null ? new Long(0, 0) : tmp0_elvis_lhs_5);
      destination_10.d(tmp$ret$61);
    }
    var tmp$ret$57 = new Goal(tmp_25, tmp_26, tmp_27, tmp_28, destination_10);
    destination_9.d(tmp$ret$57);
  }
  var goals = destination_9;
  var tmp0_2 = list(records.settings);
  var tmp$ret$62;
  $l$block_2: {
    // Inline function 'kotlin.collections.firstOrNull' call
    var _iterator__ex2g4s_13 = tmp0_2.f();
    while (_iterator__ex2g4s_13.g()) {
      var element_8 = _iterator__ex2g4s_13.h();
      if (element_8.id == 'start_day') {
        tmp$ret$62 = element_8;
        break $l$block_2;
      }
    }
    tmp$ret$62 = null;
  }
  var startRec = tmp$ret$62;
  var tmp0_safe_receiver_3 = startRec == null ? null : lng(startRec, 'value');
  var tmp1_elvis_lhs_3 = tmp0_safe_receiver_3 == null ? null : convertToInt(tmp0_safe_receiver_3);
  var startDay = tmp1_elvis_lhs_3 == null ? 1 : tmp1_elvis_lhs_3;
  return new Budget(cats, months, tx, goals, coerceIn(startDay, 1, 28));
}
function monthJs(core, ym) {
  var c = core.z9(ym);
  var cal = core.u9_1;
  var o = obj();
  o.ym = ym;
  o.start = cal.d6(ym);
  o.end = cal.e6(ym);
  o.days = cal.i6(ym);
  o.hasPlan = c.z7_1;
  o.income = toNumber(c.a8_1);
  o.extra = toNumber(c.b8_1);
  o.fixedTotal = toNumber(c.c8_1);
  o.paidFixed = toNumber(c.d8_1);
  o.unpaidFixed = toNumber(c.e8_1);
  o.loanTotal = toNumber(c.f8_1);
  o.unpaidLoans = toNumber(c.g8_1);
  o.billsTotal = toNumber(c.h8_1);
  o.unpaidBills = toNumber(c.i8_1);
  o.unpaidCount = c.j8_1;
  o.saveTotal = toNumber(c.k8_1);
  o.limitTotal = toNumber(c.l8_1);
  o.spent = toNumber(c.n8_1);
  o.unplanned = toNumber(c.o8_1);
  o.spendable = toNumber(c.p8_1);
  o.unallocated = toNumber(c.q8_1);
  o.daysLeft = c.r8_1;
  o.spentToday = toNumber(c.s8_1);
  o.dailyGuide = c.t8_1;
  o.safeToday = c.u8_1;
  var byCat = obj();
  // Inline function 'kotlin.collections.iterator' call
  var _iterator__ex2g4s = c.v8_1.w().f();
  while (_iterator__ex2g4s.g()) {
    var _destruct__k2r9zo = _iterator__ex2g4s.h();
    // Inline function 'kotlin.collections.component1' call
    var k = _destruct__k2r9zo.r();
    // Inline function 'kotlin.collections.component2' call
    var v = _destruct__k2r9zo.s();
    byCat[k] = toNumber(v);
  }
  o.byCat = byCat;
  // Inline function 'kotlin.collections.map' call
  var this_0 = c.w8_1;
  // Inline function 'kotlin.collections.mapTo' call
  var destination = ArrayList_init_$Create$_0(collectionSizeOrDefault(this_0, 10));
  var _iterator__ex2g4s_0 = this_0.f();
  while (_iterator__ex2g4s_0.g()) {
    var item = _iterator__ex2g4s_0.h();
    var x = obj();
    x.lineId = item.o7_1;
    x.catId = item.p7_1;
    x.spent = toNumber(item.q7_1);
    x.limit = toNumber(item.r7_1);
    x.planned = toNumber(item.s7_1);
    x.carried = toNumber(item.t7_1);
    x.left = toNumber(item.u7_1);
    x.pct = item.v7_1;
    x.tone = item.w7().x_1;
    destination.d(x);
  }
  // Inline function 'kotlin.collections.toTypedArray' call
  o.cats = copyToArray(destination);
  // Inline function 'kotlin.collections.filter' call
  var tmp0 = c.m8_1;
  // Inline function 'kotlin.collections.filterTo' call
  var destination_0 = ArrayList_init_$Create$();
  var _iterator__ex2g4s_1 = tmp0.f();
  while (_iterator__ex2g4s_1.g()) {
    var element = _iterator__ex2g4s_1.h();
    if (c.y8(element)) {
      destination_0.d(element);
    }
  }
  // Inline function 'kotlin.collections.map' call
  // Inline function 'kotlin.collections.mapTo' call
  var destination_1 = ArrayList_init_$Create$_0(collectionSizeOrDefault(destination_0, 10));
  var _iterator__ex2g4s_2 = destination_0.f();
  while (_iterator__ex2g4s_2.g()) {
    var item_0 = _iterator__ex2g4s_2.h();
    var tmp$ret$12 = item_0.z6_1;
    destination_1.d(tmp$ret$12);
  }
  // Inline function 'kotlin.collections.toTypedArray' call
  o.unplannedTx = copyToArray(destination_1);
  var due = obj();
  var tmp0_safe_receiver = core.s9_1.k7_1.u(ym);
  // Inline function 'kotlin.collections.orEmpty' call
  var tmp0_elvis_lhs = tmp0_safe_receiver == null ? null : tmp0_safe_receiver.y6_1;
  var _iterator__ex2g4s_3 = (tmp0_elvis_lhs == null ? emptyList() : tmp0_elvis_lhs).f();
  while (_iterator__ex2g4s_3.g()) {
    var line = _iterator__ex2g4s_3.h();
    var tmp1_safe_receiver = core.ba(line, ym);
    if (tmp1_safe_receiver == null)
      null;
    else {
      // Inline function 'kotlin.let' call
      due[line.l6_1] = tmp1_safe_receiver;
    }
  }
  o.dueDates = due;
  var guides = obj();
  // Inline function 'kotlin.collections.iterator' call
  var _iterator__ex2g4s_4 = core.aa(ym).w().f();
  while (_iterator__ex2g4s_4.g()) {
    var _destruct__k2r9zo_0 = _iterator__ex2g4s_4.h();
    // Inline function 'kotlin.collections.component1' call
    var d = _destruct__k2r9zo_0.r();
    // Inline function 'kotlin.collections.component2' call
    var g = _destruct__k2r9zo_0.s();
    guides[d] = g;
  }
  o.guides = guides;
  return o;
}
function forecastJs(f) {
  var o = obj();
  if (f == null)
    return null;
  else {
    if (f instanceof TooEarly) {
      o.kind = 'too_early';
      o.payday = f.z8_1;
      o.needDays = f.a9_1;
    } else {
      if (f instanceof Ready) {
        o.kind = 'ready';
        o.pace = f.b9_1;
        o.payday = f.c9_1;
        o.lastDay = f.d9_1;
        o.end = f.e9_1;
        o.guide = f.f9_1;
        o.ok = f.g9_1;
        o.over = f.h9_1;
        o.runOut = f.i9_1;
        o.daysShort = f.j9_1;
      } else {
        noWhenBranchMatchedException();
      }
    }
  }
  return o;
}
function sam$kotlin_Comparator$0(function_0) {
  this.ea_1 = function_0;
}
protoOf(sam$kotlin_Comparator$0).g5 = function (a, b) {
  return this.ea_1(a, b);
};
protoOf(sam$kotlin_Comparator$0).compare = function (a, b) {
  return this.g5(a, b);
};
protoOf(sam$kotlin_Comparator$0).h1 = function () {
  return this.ea_1;
};
protoOf(sam$kotlin_Comparator$0).equals = function (other) {
  var tmp;
  if (!(other == null) ? isInterface(other, Comparator) : false) {
    var tmp_0;
    if (!(other == null) ? isInterface(other, FunctionAdapter) : false) {
      tmp_0 = equals(this.h1(), other.h1());
    } else {
      tmp_0 = false;
    }
    tmp = tmp_0;
  } else {
    tmp = false;
  }
  return tmp;
};
protoOf(sam$kotlin_Comparator$0).hashCode = function () {
  return hashCode(this.h1());
};
function budgetOf$lambda(r) {
  var tmp0_elvis_lhs = lng(r, 'position');
  return tmp0_elvis_lhs == null ? new Long(-1, 2147483647) : tmp0_elvis_lhs;
}
function budgetOf$lambda_0($selector) {
  return function (a, b) {
    // Inline function 'kotlin.comparisons.compareValuesBy' call
    return compareValues($selector(a), $selector(b));
  };
}
function budgetOf$lambda_1($position) {
  return function (it) {
    return $position(it);
  };
}
function budgetOf$lambda_2(it) {
  var tmp0_elvis_lhs = lng(it, 'updated_at');
  return tmp0_elvis_lhs == null ? new Long(0, 0) : tmp0_elvis_lhs;
}
function budgetOf$lambda_3(it) {
  return it.a7_1;
}
function budgetOf$lambda_4(it) {
  return it.z6_1;
}
//region block: init
Dates_instance = new Dates();
Companion_instance = new Companion();
//endregion
//region block: exports
export {
  mysalio as mysalio,
  monthOf as monthOf,
  addMonths as addMonths,
  addDays as addDays,
};
//endregion


