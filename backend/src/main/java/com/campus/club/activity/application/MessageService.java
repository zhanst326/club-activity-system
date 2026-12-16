package com.campus.club.activity.application;
import com.campus.club.activity.dto.ActivityDtos.*;
import com.campus.club.activity.repository.MessageRepository;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.security.ActorContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class MessageService {
    private final MessageRepository repo;private final ActorContext actors;
    public MessageService(MessageRepository repo,ActorContext actors){this.repo=repo;this.actors=actors;}
    public Page<MessageView> page(int page,int size){long owner=actors.current().id();if(page<1||page>100000||size<1||size>100)throw new BusinessException(ErrorCode.E02);return repo.page(owner,page,size);}
    @Transactional public void read(long id){if(!repo.read(actors.current().id(),id))throw new BusinessException(ErrorCode.E04);}
}
