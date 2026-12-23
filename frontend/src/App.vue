<script>
export default {};
</script>
<style>
page {
  background: #f3f7f5;
  color: #192f2d;
  font:
    28rpx/1.55 -apple-system,
    BlinkMacSystemFont,
    'Microsoft YaHei',
    sans-serif;
  --g: #008572;
  --mint: #e2f5ef;
}
view,
input,
textarea,
button {
  box-sizing: border-box;
}
.wrap {
  padding: 26rpx 32rpx 48rpx;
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
  color: #e0683b;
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
.tag,
.badge,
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
  background: #fff1dd;
  color: #a85d0b;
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
  background: linear-gradient(110deg, #009780, #007565);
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
