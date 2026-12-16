package com.campus.club.activity.application;

import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

/** Code digest + AES-256-GCM ciphertext; key is external to Git and DB. */
@Service
public class CheckCodeService {
    private final PasswordEncoder passwords;
    private final String key;
    private final SecureRandom random = new SecureRandom();
    public CheckCodeService(PasswordEncoder passwords,@Value("${ACTIVITY_CODE_KEY:}") String key) {
        this.passwords=passwords; this.key=key;
    }
    public record Encoded(String hash,String cipher) {}
    private SecretKeySpec secret(){
        try { byte[] bytes=Base64.getDecoder().decode(key); if(bytes.length!=32)throw new IllegalArgumentException(); return new SecretKeySpec(bytes,"AES"); }
        catch(IllegalArgumentException ex){throw new BusinessException(ErrorCode.E08);}
    }
    private byte[] aad(long id){return ByteBuffer.allocate(Long.BYTES).putLong(id).array();}
    public Encoded generate(long id){
        String code=String.format(Locale.ROOT,"%08d",random.nextInt(100_000_000));
        try {
            byte[] iv=new byte[12];random.nextBytes(iv);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE,secret(),new GCMParameterSpec(128,iv));cipher.updateAAD(aad(id));
            byte[] encrypted=cipher.doFinal(code.getBytes(StandardCharsets.UTF_8));
            return new Encoded(passwords.encode(code),Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length+encrypted.length).put(iv).put(encrypted).array()));
        } catch(java.security.GeneralSecurityException ex){throw new BusinessException(ErrorCode.E08);}
    }
    public String decrypt(long id,String encoded){
        try {
            ByteBuffer data=ByteBuffer.wrap(Base64.getDecoder().decode(encoded));
            if(data.remaining()!=36)throw new IllegalArgumentException();
            byte[] iv=new byte[12];data.get(iv);byte[] encrypted=new byte[data.remaining()];data.get(encrypted);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,secret(),new GCMParameterSpec(128,iv));cipher.updateAAD(aad(id));
            return new String(cipher.doFinal(encrypted),StandardCharsets.UTF_8);
        }catch(java.security.GeneralSecurityException|IllegalArgumentException|NullPointerException ex){throw new BusinessException(ErrorCode.E08);}
    }
    /** S7 must check actor, registration, time window and attempt limits before calling. */
    public boolean matches(String input,String hash){return input!=null&&input.matches("[0-9]{8}")&&hash!=null&&passwords.matches(input,hash);}
}
