package enit.paiement.api.exceptionsmappers;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

import enit.paiement.exceptions.InvalidOperationException;

@Provider
public class InvalidOperationExceptionMapper implements ExceptionMapper<InvalidOperationException> {

    public Response toResponse(InvalidOperationException e) {
        return Response.status(Response.Status.BAD_REQUEST)
                .entity(e.getMessage()).type(MediaType.TEXT_PLAIN).build();
    }
}
