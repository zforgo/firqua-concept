package io.github.zforgo.firqua.devices.export;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

import jakarta.enterprise.context.control.ActivateRequestContext;
import jakarta.inject.Singleton;
import jakarta.persistence.metamodel.EntityType;

import org.hibernate.Session;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.smallrye.mutiny.tuples.Tuple3;

import io.github.zforgo.firqua.assets.AssetType;
import io.github.zforgo.firqua.assets.StationAware;
import io.github.zforgo.firqua.devices.Device;

@Singleton
@ActivateRequestContext
class DeviceExportQuery {

    private static final String QUERY_PATTERN = """
            select d.id                as deviceId,
                   d.type			   as deviceType,
                   d.version		   as version,
                   d.effectiveEnabled  as enabled,
                   ou.id               as organisationId,
                   %s                  as ipAddress,
                   %s                  as stationId,
                   d.name              as label_device_name,
                   a.name              as label_asset_name,
                   ou.slug             as label_organisation_unit
            from Device d
            join d.asset a
            join d.organisationUnit ou
            %s
            where a.type in :types
            """;

    private final String query;

    DeviceExportQuery() {
        var session = Device.getSession();
        var queryParts = buildQueryPars(session);
        query = QUERY_PATTERN
                .formatted(
                        coalesce(queryParts.getItem2()), //IPs
                        coalesce(queryParts.getItem3()), //stationIds
                        queryParts.getItem1() //joins
                );
    }

    String query() {
        return query;
    }

    private Tuple3<StringJoiner, List<String>, List<String>> buildQueryPars(Session session) {
        return QuarkusTransaction.requiringNew().call(
                () -> {
                    var metamodel = session.getMetamodel();
                    var joins = new StringJoiner("\n");
                    var ipExpressions = new ArrayList<String>();
                    var stationExpressions = new ArrayList<String>();

                    var count = 0;
                    for (var type : AssetType.IP_ADDRESS_AWARE) {
                        var entity = metamodel.entity(type.entityClass());
                        var alias = "a" + count++;

                        requireAttribute(entity, "ipAddress");
                        joins.add("left join treat(d.asset as %s) %s".formatted(entity.getName(), alias));
                        joins.add("left join %s.ipAddress %s_ip".formatted(alias, alias));
                        ipExpressions.add(alias + "_ip.address");

                        if (StationAware.class.isAssignableFrom(type.entityClass())) {
                            requireAttribute(entity, "stationId");
                            stationExpressions.add(alias + ".stationId");
                        }

                    }
                    return Tuple3.of(joins, ipExpressions, stationExpressions);
                }
        );
    }

    private static void requireAttribute(EntityType<?> e, String name) {
        try {
            e.getAttribute(name);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(
                    e.getName() + " implements the interface but has no mapped '" + name + "' attribute", ex
            );
        }
    }

    private static String coalesce(List<String> expressions) {
        return switch (expressions.size()) {
            case 0 -> "cast(null as String)";
            case 1 -> expressions.getFirst();
            default -> "coalesce(" + String.join(", ", expressions) + ")";
        };
    }
}
