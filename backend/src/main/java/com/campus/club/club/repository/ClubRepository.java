package com.campus.club.club.repository;

import com.campus.club.club.domain.Club;
import com.campus.club.club.domain.ClubReview;
import com.campus.club.club.infrastructure.ClubMapper;
import com.campus.club.club.infrastructure.ClubReviewMapper;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Persistence facade for the club aggregate. Lock order: club then review. */
@Repository
public class ClubRepository {
    private final ClubMapper clubs;
    private final ClubReviewMapper reviews;
    public ClubRepository(ClubMapper clubs, ClubReviewMapper reviews) { this.clubs=clubs; this.reviews=reviews; }
    public Club find(long id) { return clubs.selectById(id); }
    public Club lock(long id) { return clubs.lockById(id); }
    public Club lockName(String name) { return clubs.lockByName(name); }
    public void insert(Club club) { clubs.insert(club); }
    public void insertReview(ClubReview review) { reviews.insert(review); }
    public void updateProfile(long id,String intro,String contact) { clubs.updateProfile(id,intro,contact); }
    public void resubmit(long id,String category,String intro,String contact) { clubs.resubmit(id,category,intro,contact); }
    public void updateValidity(long id,String status,String year) { clubs.updateValidity(id,status,year); }
    public ClubReview findReview(long id) { return reviews.selectById(id); }
    public ClubReview lockReview(long id) { return reviews.lockById(id); }
    public long annualOpenOrApproved(long id,String year) { return reviews.annualOpenOrApproved(id,year); }
    public int decide(long id,String status,long reviewer,String opinion,LocalDateTime now) { return reviews.decide(id,status,reviewer,opinion,now); }
    public List<Club> publicPage(String year,String keyword,int size,long offset) { return clubs.publicPage(year,keyword,size,offset); }
    public long publicCount(String year,String keyword) { return clubs.publicCount(year,keyword); }
    public List<Club> ownedPage(long owner,int size,long offset) { return clubs.ownedPage(owner,size,offset); }
    public long ownedCount(long owner) { return clubs.ownedCount(owner); }
    public List<ClubReview> ownedReviews(long owner,int size,long offset) { return reviews.ownedPage(owner,size,offset); }
    public long ownedReviewCount(long owner) { return reviews.ownedCount(owner); }
    public List<ClubReview> adminReviews(String state,int size,long offset) { return reviews.adminPage(state,size,offset); }
    public long adminReviewCount(String state) { return reviews.adminCount(state); }
    public List<String> semesterNames(LocalDate date) { return clubs.currentSemesterNames(date); }
}
