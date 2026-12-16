package com.campus.club.club.application;

import com.campus.club.club.repository.ClubRepository;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.regex.Pattern;

/** Resolve configured school year from DB-T15, not the client or OS timezone. */
@Service
public class SchoolYearService {
    private static final Pattern YEAR=Pattern.compile("^([0-9]{4})-([0-9]{4})");
    private final ClubRepository repository;
    public SchoolYearService(ClubRepository repository) { this.repository=repository; }
    public String currentYear() {
        List<String> names=repository.semesterNames(LocalDate.now(ZoneId.of("Asia/Shanghai")));
        if(names.size()!=1) throw new BusinessException(ErrorCode.E05,"当前学期配置缺失或重叠，请联系管理员");
        var match=YEAR.matcher(names.getFirst());
        if(!match.find() || Integer.parseInt(match.group(2))!=Integer.parseInt(match.group(1))+1)
            throw new BusinessException(ErrorCode.E05,"学期名称必须以连续学年开头，例如2026-2027");
        return match.group();
    }
}
