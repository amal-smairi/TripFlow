package enit.paiement.api.exceptionsmappers;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

import enit.paiement.exceptions.AccesRefuseException;

@Provider
public class AccesRefuseExceptionMapper implements ExceptionMapper<AccesRefuseException> {

    public Response toResponse(AccesRefuseException e) {
        return Response.status(Response.Status.FORBIDDEN)
                .entity(e.getMessage()).type(MediaType.TEXT_PLAIN).build();
    }
}
