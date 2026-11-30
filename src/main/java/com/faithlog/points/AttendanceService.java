package com.faithlog.points;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttendanceService {
 private static final ZoneId SEOUL=ZoneId.of("Asia/Seoul");
 private static final long POINTS=50;
 private final PointWalletService wallet;
 private final PointTransactionRepository transactions;
 private final Clock clock;
 public AttendanceService(PointWalletService wallet,PointTransactionRepository transactions,Clock clock) {
  this.wallet=wallet;this.transactions=transactions;this.clock=clock;
 }
 @Transactional public Result status(Long userId) {
  return today(userId,false);
 }
 @Transactional public Result claim(Long userId) {
  return today(userId,true);
 }
 private Result today(Long userId,boolean claim) {
  wallet.lockAccount(userId);
  LocalDate date=LocalDate.now(clock.withZone(SEOUL));
  String businessKey=key(date);
  var existing=transactions.findByUserIdAndBusinessKey(userId,businessKey);
  if (claim && existing.isEmpty()) {
   wallet.settle(userId,POINTS,businessKey);
  }
  return new Result(date,existing.map(PointTransaction::delta).orElse(POINTS),
   claim || existing.isPresent(),wallet.wallet(userId).balance());
 }
 private static String key(LocalDate date) {return "attendance:"+date;}
 public record Result(LocalDate date,long points,boolean claimed,long balance) {}
}
