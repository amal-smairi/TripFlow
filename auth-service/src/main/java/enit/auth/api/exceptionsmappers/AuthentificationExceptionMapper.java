package enit.auth.api.exceptionsmappers;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

import enit.auth.exceptions.AuthentificationException;

@Provider
public class AuthentificationExceptionMapper implements ExceptionMapper<AuthentificationException> {

    public Response toResponse(AuthentificationException e) {
        return Response.status(Response.Status.UNAUTHORIZED)
                .entity(e.getMessage()).type(MediaType.TEXT_PLAIN).build();
    }
}
