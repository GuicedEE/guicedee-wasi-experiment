package com.guicedee.wasi.contracts;

import com.guicedee.rest.client.annotations.Endpoint;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;

@Path("/item")
@Endpoint(url = "/item", method = "POST")
public interface ItemResource {
    @POST @Consumes("application/json") @Produces("application/json")
    Item echo(Item item);
}
