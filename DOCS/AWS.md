## AWS Deployment

This project can be deployed on AWS using a container-based setup. The recommended production approach is to run the `wallet-service` container on **Amazon ECS** or **Amazon EKS**, while using managed AWS services for the supporting infrastructure.

### Recommended AWS services

- **Application runtime:** Amazon ECS or Amazon EKS
- **Database:** Amazon RDS for PostgreSQL or Aurora PostgreSQL
- **Cache / lock store:** Amazon ElastiCache for Redis
- **Message broker:** Amazon MQ for RabbitMQ
- **Container registry:** Amazon ECR
- **Secrets management:** AWS Secrets Manager or AWS Systems Manager Parameter Store
- **Logging / monitoring:** Amazon CloudWatch

### Deployment approach

1. Build the application into a Docker image.
2. Push the image to **Amazon ECR**.
3. Deploy the container to **ECS** or **EKS**.
4. Point the application to the managed AWS services instead of local container hostnames.
5. Store credentials and connection details in **Secrets Manager** or **Parameter Store**.
6. Place the application and data services in private subnets and use security groups to allow only required traffic.

### Configuration changes for AWS

When deploying to AWS, update `application.yml` or environment variables so they reference AWS-managed endpoints instead of Docker service names:

- `spring.datasource.url` → RDS / Aurora PostgreSQL endpoint
- `spring.data.redis.host` → ElastiCache Redis endpoint
- `spring.rabbitmq.host` → Amazon MQ RabbitMQ endpoint

Also make sure the gRPC port is exposed correctly, typically `9090`, and that your load balancer or service networking allows that traffic.

### Example AWS flow

A typical production flow looks like this:

- Build and test the app locally
- Create a Docker image
- Push the image to ECR
- Deploy to ECS or EKS
- Connect to RDS/Aurora, ElastiCache, and Amazon MQ
- Monitor logs and metrics in CloudWatch

### Notes

For production deployments, avoid hardcoding usernames, passwords, or broker URLs in source control. Use environment variables or AWS secret storage instead. If you need high availability, deploy the application across multiple availability zones and use managed AWS services with multi-AZ support.