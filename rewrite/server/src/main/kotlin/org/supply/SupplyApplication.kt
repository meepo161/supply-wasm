package org.supply

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class SupplyApplication

fun main(args: Array<String>) {
    runApplication<SupplyApplication>(*args)
}
