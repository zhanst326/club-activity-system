package com.campus.club.venue.repository;
import com.campus.club.venue.domain.*;
import com.campus.club.venue.infrastructure.*;
import com.campus.club.activity.domain.Activity;
import com.campus.club.activity.infrastructure.ActivityMapper;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class VenueRepository {
    private final VenueMapper venues;
    private final BookingMapper bookings;
    private final ActivityMapper activities;
    public VenueRepository(VenueMapper venues,BookingMapper bookings,ActivityMapper activities) {
        this.venues=venues; this.bookings=bookings; this.activities=activities;
    }
    public Venue find(long id){return venues.selectById(id);}
    public Venue lock(long id){return venues.lock(id);}
    public void insert(Venue v){venues.insert(v);}
    public void update(Venue v){venues.updateById(v);}
    public List<Venue> page(int size,long offset){return venues.page(size,offset);}
    public long count(){return venues.countAll();}
    public int maxConfirmed(long venue){return bookings.maxConfirmedCapacity(venue);}
    public long overlaps(long venue,LocalDateTime start,LocalDateTime end,long exclude){return bookings.overlaps(venue,start,end,exclude);}
    public List<Booking> live(long activity){return bookings.live(activity);}
    public void insertBooking(Booking b){bookings.insert(b);}
    public int transition(long id,String previous,String next){return bookings.transition(id,previous,next);}
    public List<Booking> mine(long owner){return bookings.mine(owner);}
    public Activity lockActivity(long id){return activities.lock(id);}
    public void insertActivity(Activity a){activities.insert(a);}
    public List<Activity> drafts(long owner){return activities.drafts(owner);}
}
