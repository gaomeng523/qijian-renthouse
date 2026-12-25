<script>
export default {};
</script>
<style>
/* #ifdef H5 */
:root,
/* #endif */
page {
  --color-primary: #008572;
  --color-primary-hover: #006f60;
  --color-primary-active: #00594e;
  --color-primary-subtle: #e6f6f3;
  --color-primary-border: #88d3c6;
  --color-on-primary: #ffffff;
  --color-price: #e0683b;

  --gray-0: #fff;
  --gray-50: #f7f8fa;
  --gray-100: #f1f3f6;
  --gray-200: #e4e7ec;
  --gray-300: #cbd1da;
  --gray-400: #98a2b3;
  --gray-500: #667085;
  --gray-600: #475467;
  --gray-700: #344054;
  --gray-800: #222e40;
  --gray-900: #161f2e;
  --color-text: var(--gray-900);
  --color-text-secondary: var(--gray-600);
  --color-text-tertiary: var(--gray-500);
  --color-border: var(--gray-200);
  --color-border-strong: var(--gray-300);
  --color-bg: var(--gray-100);
  --color-surface: var(--gray-0);
  --color-surface-muted: var(--gray-50);

  --color-success-fg: #23733b;
  --color-success-bg: #edf9ef;
  --color-success-border: #bce6c6;
  --color-warning-fg: #924f08;
  --color-warning-bg: #fff7e6;
  --color-warning-border: #f5d599;
  --color-danger-fg: #b42318;
  --color-danger-bg: #fff1f0;
  --color-danger-border: #ffc9c5;
  --color-info-fg: #2059ad;
  --color-info-bg: #eef5ff;
  --color-info-border: #bfd8ff;
  --color-neutral-fg: var(--gray-600);
  --color-neutral-bg: var(--gray-100);
  --color-neutral-border: var(--gray-200);

  --space-1: 8rpx;
  --space-2: 16rpx;
  --space-3: 24rpx;
  --space-4: 32rpx;
  --space-5: 48rpx;
  --space-6: 64rpx;
  --radius-sm: 12rpx;
  --radius-lg: 24rpx;
  --text-sm: 24rpx;
  --text-md: 28rpx;
  --text-lg: 32rpx;
  --heading-sm: 36rpx;
  --heading-md: 40rpx;
}
page {
  background: var(--color-bg);
  color: var(--color-text);
  font:
    28rpx/1.55 -apple-system,
    BlinkMacSystemFont,
    'Microsoft YaHei',
    sans-serif;
  --g: var(--color-primary);
  --mint: #e2f5ef;
}
view,
input,
textarea,
button {
  box-sizing: border-box;
}
button,
input,
textarea,
picker {
  min-width: 32px;
  min-height: 32px;
}
button.primary, .bottom button {
  min-height: 40px;
}
.tap-target, .chip.tap-target {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 32px;
  min-width: 32px;
  box-sizing: border-box;
}
.wrap {
  padding: 26rpx 32rpx 48rpx;
}
.list-tools {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-bottom: var(--space-2);
  color: var(--color-text-secondary);
  font-size: var(--text-sm);
}
.list-tools button,
.remove-favorite {
  min-height: 34px;
  min-width: 34px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0 var(--space-2);
  line-height: 72rpx;
  font-size: var(--text-md);
  color: var(--color-primary);
  background: transparent;
  border-radius: var(--radius-sm);
}
.list-tools button:last-child {
  background: var(--color-primary-subtle);
}
.remove-favorite {
  flex: none;
  padding: 0 var(--space-1);
}
.paper {
  background: #fffefa;
  min-height: 100vh;
}
.card {
  background: #fff;
  border-radius: 26rpx;
  padding: 28rpx;
  margin-bottom: 22rpx;
}
.line,
.end,
.row,
.chips {
  display: flex;
  align-items: center;
  gap: 16rpx;
}
.line {
  justify-content: space-between;
}
.end {
  justify-content: flex-end;
  margin-top: 24rpx;
}
.chips {
  flex-wrap: wrap;
  gap: 12rpx;
  margin: 16rpx 0;
}
.fill {
  flex: 1;
  min-width: 0;
}
.name {
  font-weight: 650;
  font-size: 32rpx;
}
.title {
  font-size: 38rpx;
  font-weight: bold;
  margin: 26rpx 0 18rpx;
}
.sub {
  font-size: 24rpx;
  color: #6c807c;
  margin: 10rpx 0;
}
.price {
  color: var(--color-price);
  font-size: 38rpx;
  font-weight: bold;
}
.price text {
  font-weight: 400;
  font-size: 24rpx;
}
.chip,
.badge,
.tag {
  display: inline-block;
  background: #f1f4f1;
  border-radius: 15rpx;
  padding: 12rpx 20rpx;
  font-size: 24rpx;
}
.tag, .badge {
  background: var(--color-neutral-bg);
  color: var(--color-neutral-fg);
}
.badge.CONFIRMED, .badge.ACTIVE, .badge.RESOLVED, .badge.PAID {
  background: var(--color-success-bg);
  color: var(--color-success-fg);
}
.active,
.soft {
  background: var(--mint);
  color: #007762;
}
.tag {
  padding: 4rpx 10rpx;
  border-radius: 7rpx;
  font-size: 22rpx;
}
.PENDING,
.UNPAID,
.PENDING_PAY {
  background: var(--color-warning-bg);
  color: var(--color-warning-fg);
}
.CANCELLED,
.TERMINATED,
.REJECTED {
  background: #edf1ef;
  color: #697b77;
}
button {
  margin: 0;
  font-size: 28rpx;
  border-radius: 18rpx;
  line-height: 1.5;
  padding: 18rpx 26rpx;
  background: #f0f4f2;
  color: #28544d;
  white-space: nowrap;
}
button::after {
  border: 0;
}
.primary {
  background: var(--g);
  color: white;
}
.big {
  width: 100%;
  padding: 24rpx;
  margin-top: 32rpx;
}
.link {
  color: #008572;
}
.field {
  padding: 26rpx 0;
  border-bottom: 1px solid #edf0ed;
  display: flex;
  align-items: center;
  gap: 16rpx;
}
.field input {
  flex: 1;
  text-align: right;
}
.field textarea {
  width: 100%;
  height: 160rpx;
}
.empty {
  text-align: center;
  padding: 90rpx 20rpx;
  color: #71847f;
}
.bottom {
  position: fixed;
  z-index: 3;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 20rpx 32rpx calc(20rpx + env(safe-area-inset-bottom));
  background: white;
  border-top: 1px solid #eee;
}
.bottom button {
  flex: 1;
  padding: 22rpx 12rpx;
}
.thumb {
  width: 160rpx;
  height: 120rpx;
  border-radius: 18rpx;
  flex: none;
}
.break {
  overflow-wrap: anywhere;
  word-break: break-all;
}
.cut {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.avatar {
  width: 90rpx;
  height: 90rpx;
  border-radius: 50%;
  background: #dcf3eb;
  text-align: center;
  line-height: 90rpx;
  color: var(--g);
  font-weight: bold;
}
.advisory {
  background: linear-gradient(106deg, #e2f5ef, #ecf9f0 58%, #fff7e5);
  border: 1px solid #d5ece3;
  border-radius: 30rpx;
  padding: 24rpx;
  box-shadow: 0 8rpx 24rpx #15564809;
  color: #066858;
}
.advisory .sub {
  margin: 3rpx 0 0;
  color: #50756c;
}
.advisor-icon {
  width: 80rpx;
  height: 80rpx;
  flex: none;
}
.advisor-arrow {
  font-size: 44rpx;
  line-height: 1;
  color: #008572;
}
.card {
  border: 1px solid #e5eeeb;
  box-shadow: 0 6rpx 24rpx #18353106;
}
.badge,
.chip,
.tag {
  border-radius: 80rpx;
}
.primary {
  background: var(--color-primary);
  font-weight: 600;
}
.bottom {
  background: #fffefa;
  border-color: #e5eeeb;
  box-shadow: 0 -8rpx 35rpx #1636320a;
}
.bottom button {
  border-radius: 50rpx;
}
button.primary[disabled] {
  background: #def1eb !important;
  color: #477169 !important;
  box-shadow: none;
}
</style>
