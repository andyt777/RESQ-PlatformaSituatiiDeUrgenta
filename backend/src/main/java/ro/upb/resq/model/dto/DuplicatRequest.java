package ro.upb.resq.model.dto;

import java.io.Serial;
import java.io.Serializable;

/**
 * Decizia coordonatorului pentru un grup de posibile duplicate:
 * fie alege cererea care rămâne (celelalte devin DUPLICAT), fie respinge gruparea.
 */
public class DuplicatRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long cerereReprezentativaId;
    private boolean respinge;

    public DuplicatRequest() {
    }

    public DuplicatRequest(Long cerereReprezentativaId, boolean respinge) {
        this.cerereReprezentativaId = cerereReprezentativaId;
        this.respinge = respinge;
    }

    public Long getCerereReprezentativaId() {
        return cerereReprezentativaId;
    }

    public void setCerereReprezentativaId(Long cerereReprezentativaId) {
        this.cerereReprezentativaId = cerereReprezentativaId;
    }

    public boolean isRespinge() {
        return respinge;
    }

    public void setRespinge(boolean respinge) {
        this.respinge = respinge;
    }
}
