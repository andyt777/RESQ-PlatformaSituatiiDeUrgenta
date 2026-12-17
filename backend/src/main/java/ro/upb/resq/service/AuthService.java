package ro.upb.resq.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.audit.Auditat;
import ro.upb.resq.config.Validari;
import ro.upb.resq.model.dto.LoginDto;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.security.JwtUtil;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.util.Locale;
import java.util.Optional;

@Service
public class AuthService {

    static final String MESAJ_ESEC = "Email sau parolă greșite.";

    private final UtilizatorRepository utilizatori;
    private final PasswordEncoder encoder;
    private final JwtUtil jwtUtil;
    private final Clock clock;
    private final UtilizatorCurent utilizatorCurent;
    private final RefreshTokenService refreshTokens;
    /** Hash fals: când emailul nu există, tot rulăm o verificare BCrypt, ca timpul să fie la fel. */
    private final String hashFals;

    @Autowired
    public AuthService(UtilizatorRepository utilizatori, PasswordEncoder encoder, JwtUtil jwtUtil, Clock clock,
                       UtilizatorCurent utilizatorCurent,
                       @Autowired(required = false) RefreshTokenService refreshTokens) {
        this.utilizatori = utilizatori;
        this.encoder = encoder;
        this.jwtUtil = jwtUtil;
        this.clock = clock;
        this.utilizatorCurent = utilizatorCurent;
        this.refreshTokens = refreshTokens;
        this.hashFals = encoder.encode("parola-inexistenta-pentru-egalizarea-timpului");
    }

    public AuthService(UtilizatorRepository utilizatori, PasswordEncoder encoder, JwtUtil jwtUtil, Clock clock,
                       UtilizatorCurent utilizatorCurent) {
        this(utilizatori, encoder, jwtUtil, clock, utilizatorCurent, null);
    }

    /**
     * Același mesaj și aproximativ același timp pentru „email inexistent” și „parolă greșită”,
     * ca un atacator să nu poată afla ce conturi există.
     */
    @Transactional(readOnly = true)
    public LoginDto login(String email, String parola) {
        if (!Validari.parolaIncapeInBcrypt(parola)) {
            throw new BadCredentialsException(MESAJ_ESEC); // nicio parolă validă nu e atât de lungă
        }
        Optional<Utilizator> gasit = utilizatori.findByEmail(email.trim().toLowerCase(Locale.ROOT));
        if (gasit.isEmpty()) {
            encoder.matches(parola, hashFals);
            throw new BadCredentialsException(MESAJ_ESEC);
        }
        Utilizator utilizator = gasit.get();
        if (!utilizator.verificaParola(parola, encoder)) {
            throw new BadCredentialsException(MESAJ_ESEC);
        }
        return new LoginDto(jwtUtil.genereaza(utilizator), jwtUtil.expiraLa(clock.instant()),
                utilizator.getId(), utilizator.getNume(), utilizator.getEmail(), utilizator.getRol());
    }

    /**
     * Deconectare: crește versiunea tokenului, deci TOATE tokenurile JWT emise până acum pentru cont
     * (inclusiv cele de pe alte dispozitive) devin invalide imediat (JwtFiltru compară versiunea).
     */
    @Transactional
    @Auditat(actiune = TipActiune.DECONECTARE, entitate = "Utilizator", tintaUtilizatorCurent = true)
    public void logout() {
        Utilizator utilizator = utilizatorCurent.obtine();
        utilizator.invalideazaTokenurile();
        if (refreshTokens != null) {
            refreshTokens.revocaToatePentru(utilizator.getId());
        }
    }
}
