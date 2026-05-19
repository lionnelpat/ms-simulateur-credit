package bank.cbao.ms_simulateur_credit.dto.email;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailDTO {

    private String destination;
    private String subject;
    private String body;
    private String source;
    private String cc;
}
