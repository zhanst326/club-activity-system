package com.campus.club.participation;
import com.campus.club.participation.application.CheckAttemptLimiter;
import com.campus.club.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CheckAttemptLimiterTest {
 @Test void limitsEachAccountIndependently(){var limiter=new CheckAttemptLimiter();for(int i=0;i<5;i++)limiter.consume(4);assertThrows(BusinessException.class,()->limiter.consume(4));assertDoesNotThrow(()->limiter.consume(5));}
}
