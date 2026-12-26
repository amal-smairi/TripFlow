package enit.auth.api.exceptionsmappers;

import javax.ws.rs.core.HttpHeaders;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

import enit.auth.exceptions.TropDEssaisException;

@Provider
public class TropDEssaisExceptionMapper implements ExceptionMapper<TropDEssaisException> {

    public Response toResponse(TropDEssaisException e) {
        return Response.status(429).header(HttpHeaders.RETRY_AFTER, e.getAttenteS())
                .entity(e.getMessage()).type(MediaType.TEXT_PLAIN).build();
    }
}
