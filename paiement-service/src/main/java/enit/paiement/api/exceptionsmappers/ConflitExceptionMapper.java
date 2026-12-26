package enit.paiement.api.exceptionsmappers;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

import enit.paiement.exceptions.ConflitException;

@Provider
public class ConflitExceptionMapper implements ExceptionMapper<ConflitException> {

    public Response toResponse(ConflitException e) {
        return Response.status(Response.Status.CONFLICT)
                .entity(e.getMessage()).type(MediaType.TEXT_PLAIN).build();
    }
}
